package com.wordgame.service;

import com.wordgame.dto.cache.GameSessionCache;
import com.wordgame.dto.request.ValidateWordRequest;
import com.wordgame.dto.response.LevelResponse;
import com.wordgame.dto.response.ValidationResponse;
import com.wordgame.exception.InvalidSessionException;
import com.wordgame.exception.ResourceNotFoundException;
import com.wordgame.exception.WordValidationException;
import com.wordgame.model.GameSession;
import com.wordgame.model.Level;
import com.wordgame.model.ScoreHistory;
import com.wordgame.model.SessionStatus;
import com.wordgame.model.User;
import com.wordgame.repository.GameSessionRepository;
import com.wordgame.repository.LevelRepository;
import com.wordgame.repository.ScoreHistoryRepository;
import com.wordgame.repository.UserRepository;
import com.wordgame.util.ScoreCalculator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class GameService {

    private static final String SESSION_KEY_PREFIX = "session:";

    private final GameSessionRepository gameSessionRepository;
    private final LevelRepository levelRepository;
    private final UserRepository userRepository;
    private final ScoreHistoryRepository scoreHistoryRepository;
    private final WordValidationService wordValidationService;
    private final LeaderboardService leaderboardService;
    private final RedisTemplate<String, Object> redisTemplate;

    @Value("${game.session.cache-ttl-minutes:120}")
    private long cacheTtlMinutes;

    // ------------------------------------------------------------------
    // Start / resume a session
    // ------------------------------------------------------------------

    @Transactional
    public LevelResponse startSession(String username, Long levelId) {
        User user = getUser(username);
        Level level = levelRepository.findById(levelId)
                .orElseThrow(() -> new ResourceNotFoundException("Level not found: " + levelId));

        GameSession session = gameSessionRepository
                .findByUserIdAndLevelIdAndStatus(user.getId(), levelId, SessionStatus.IN_PROGRESS)
                .orElseGet(() -> gameSessionRepository.save(
                        GameSession.builder()
                                .user(user)
                                .level(level)
                                .status(SessionStatus.IN_PROGRESS)
                                .currentScore(0)
                                .startedAt(LocalDateTime.now())
                                .build()));

        GameSessionCache cache = toCache(session, level);
        cacheSession(cache);

        return toLevelResponse(session, level);
    }

    // ------------------------------------------------------------------
    // Validate a submitted word
    // ------------------------------------------------------------------

    @Transactional
    public ValidationResponse validateWord(ValidateWordRequest request, String username) {
        User user = getUser(username);
        GameSessionCache cache = loadOrRehydrateCache(request.getSessionId());

        if (!cache.getUserId().equals(user.getId())) {
            throw new InvalidSessionException("This session does not belong to the authenticated user");
        }
        if (!"IN_PROGRESS".equals(cache.getStatus())) {
            throw new InvalidSessionException("This session has already ended");
        }

        String word = request.getWord() == null ? "" : request.getWord().trim().toUpperCase();

        try {
            wordValidationService.validateSubmission(word, cache.getLetters(), cache.getCenterLetter(), cache.getFoundWords());
        } catch (WordValidationException ex) {
            // Per spec: an invalid word is still a 200 OK with valid=false, not an HTTP error.
            return ValidationResponse.builder()
                    .valid(false)
                    .message(ex.getMessage())
                    .scoreGained(0)
                    .totalSessionScore(cache.getCurrentScore())
                    .isPangram(false)
                    .levelCompleted(false)
                    .build();
        }

        boolean pangram = ScoreCalculator.isPangram(word, cache.getLetters());
        int scoreGained = ScoreCalculator.calculateScore(word, cache.getLetters());

        cache.getFoundWords().add(word);
        cache.setCurrentScore(cache.getCurrentScore() + scoreGained);

        boolean levelCompleted = cache.getCurrentScore() >= cache.getMinScoreToPass();
        if (levelCompleted) {
            cache.setStatus("COMPLETED");
        }

        cacheSession(cache);

        if (levelCompleted) {
            completeSession(cache, user);
        }

        return ValidationResponse.builder()
                .valid(true)
                .message("Valid word!")
                .scoreGained(scoreGained)
                .totalSessionScore(cache.getCurrentScore())
                .isPangram(pangram)
                .levelCompleted(levelCompleted)
                .build();
    }

    // ------------------------------------------------------------------
    // Redis <-> Postgres sync
    // ------------------------------------------------------------------

    /** Flush a single session's live state from Redis down to Postgres. Always called on completion. */
    @Transactional
    public void flushToDatabase(GameSessionCache cache) {
        GameSession session = gameSessionRepository.findById(cache.getSessionId())
                .orElseThrow(() -> new ResourceNotFoundException("Session not found: " + cache.getSessionId()));

        session.setFoundWords(Set.copyOf(cache.getFoundWords()));
        session.setCurrentScore(cache.getCurrentScore());
        session.setStatus(SessionStatus.valueOf(cache.getStatus()));
        if ("COMPLETED".equals(cache.getStatus()) && session.getEndedAt() == null) {
            session.setEndedAt(LocalDateTime.now());
        }
        gameSessionRepository.save(session);
    }

    private void completeSession(GameSessionCache cache, User user) {
        flushToDatabase(cache);

        user.setTotalScore(user.getTotalScore() + cache.getCurrentScore());
        userRepository.save(user);

        scoreHistoryRepository.save(ScoreHistory.builder()
                .user(user)
                .score(cache.getCurrentScore())
                .achievedAt(LocalDateTime.now())
                .build());

        leaderboardService.updateScore(user.getUsername(), user.getTotalScore());

        // Session is finished; drop the hot-path cache entry now that Postgres is the source of truth.
        redisTemplate.delete(SESSION_KEY_PREFIX + cache.getSessionId());
    }

    /**
     * Periodic safety-net flush: syncs every still-active Redis session back to Postgres,
     * in case the app restarts or a session is abandoned mid-play without ever completing.
     * Runs every 5 minutes; the per-word hot path stays entirely in Redis for latency.
     */
    @Scheduled(fixedRateString = "PT5M")
    public void scheduledFlush() {
        Set<String> keys = redisTemplate.keys(SESSION_KEY_PREFIX + "*");
        if (keys == null || keys.isEmpty()) {
            return;
        }
        int flushed = 0;
        for (String key : keys) {
            Object raw = redisTemplate.opsForValue().get(key);
            if (raw instanceof GameSessionCache cache && "IN_PROGRESS".equals(cache.getStatus())) {
                try {
                    flushToDatabase(cache);
                    flushed++;
                } catch (Exception e) {
                    log.warn("Failed to flush session {} to DB: {}", key, e.getMessage());
                }
            }
        }
        if (flushed > 0) {
            log.debug("Scheduled flush synced {} active session(s) to Postgres", flushed);
        }
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    private GameSessionCache loadOrRehydrateCache(UUID sessionId) {
        Object cached = redisTemplate.opsForValue().get(SESSION_KEY_PREFIX + sessionId);
        if (cached instanceof GameSessionCache cache) {
            return cache;
        }

        // Cache miss (expired / app restart) - rebuild from Postgres.
        GameSession session = gameSessionRepository.findById(sessionId)
                .orElseThrow(() -> new InvalidSessionException("Unknown or expired session: " + sessionId));
        Level level = session.getLevel();

        GameSessionCache cache = toCache(session, level);
        cacheSession(cache);
        return cache;
    }

    private void cacheSession(GameSessionCache cache) {
        redisTemplate.opsForValue().set(
                SESSION_KEY_PREFIX + cache.getSessionId(), cache, Duration.ofMinutes(cacheTtlMinutes));
    }

    private GameSessionCache toCache(GameSession session, Level level) {
        return GameSessionCache.builder()
                .sessionId(session.getId())
                .userId(session.getUser().getId())
                .levelId(level.getId())
                .letters(level.getLetters())
                .centerLetter(level.getCenterLetter())
                .minScoreToPass(level.getMinScoreToPass())
                .foundWords(session.getFoundWords() == null ? new java.util.HashSet<>() : new java.util.HashSet<>(session.getFoundWords()))
                .currentScore(session.getCurrentScore())
                .status(session.getStatus().name())
                .build();
    }

    private LevelResponse toLevelResponse(GameSession session, Level level) {
        return LevelResponse.builder()
                .sessionId(session.getId())
                .levelId(level.getId())
                .levelNumber(level.getLevelNumber())
                .letters(level.getLetters())
                .centerLetter(level.getCenterLetter())
                .minScoreToPass(level.getMinScoreToPass())
                .currentScore(session.getCurrentScore())
                .foundWords(session.getFoundWords())
                .status(session.getStatus().name())
                .build();
    }

    private User getUser(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + username));
    }
}
