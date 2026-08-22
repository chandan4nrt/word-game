package com.wordgame.repository;

import com.wordgame.model.GameSession;
import com.wordgame.model.SessionStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface GameSessionRepository extends JpaRepository<GameSession, UUID> {

    Optional<GameSession> findByUserIdAndLevelIdAndStatus(UUID userId, Long levelId, SessionStatus status);
}
