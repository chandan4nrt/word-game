package com.wordgame.service;

import com.wordgame.dto.response.LeaderboardResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class LeaderboardService {

    private static final String LEADERBOARD_KEY = "leaderboard:global";
    private static final String TOPIC_LEADERBOARD = "/topic/leaderboard";
    private static final int BROADCAST_TOP_N = 50;

    private final StringRedisTemplate stringRedisTemplate;
    private final SimpMessagingTemplate messagingTemplate;

    /** Call this any time a user's totalScore changes so the sorted set stays in sync. */
    public void updateScore(String username, long totalScore) {
        stringRedisTemplate.opsForZSet().add(LEADERBOARD_KEY, username, totalScore);
        broadcastTopPlayers();
    }

    /**
     * Push the current top players to all clients subscribed to /topic/leaderboard.
     * Failures are logged and swallowed: a WebSocket outage must never break
     * gameplay or score persistence.
     */
    private void broadcastTopPlayers() {
        try {
            List<LeaderboardResponse> topPlayers = getTopPlayers(BROADCAST_TOP_N);
            messagingTemplate.convertAndSend(TOPIC_LEADERBOARD, topPlayers);
        } catch (Exception e) {
            log.warn("Failed to broadcast leaderboard update over WebSocket: {}", e.getMessage());
        }
    }

    /** Top N players, highest score first, via ZREVRANGE with scores. */
    public List<LeaderboardResponse> getTopPlayers(int count) {
        Set<ZSetOperations.TypedTuple<String>> topN =
                stringRedisTemplate.opsForZSet().reverseRangeWithScores(LEADERBOARD_KEY, 0, count - 1);

        List<LeaderboardResponse> result = new ArrayList<>();
        if (topN == null) {
            return result;
        }

        int rank = 1;
        for (ZSetOperations.TypedTuple<String> tuple : topN) {
            result.add(LeaderboardResponse.builder()
                    .rank(rank++)
                    .username(tuple.getValue())
                    .score(tuple.getScore() == null ? 0 : tuple.getScore().longValue())
                    .build());
        }
        return result;
    }
}
