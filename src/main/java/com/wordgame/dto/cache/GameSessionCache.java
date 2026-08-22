package com.wordgame.dto.cache;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Plain, Jackson-friendly snapshot of a GameSession, cached in Redis under key
 * "session:{sessionId}" so every word submission can be validated/updated
 * without hitting Postgres. Deliberately decoupled from the JPA entity to
 * avoid lazy-loading proxies leaking into the serialized form.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GameSessionCache implements Serializable {

    private UUID sessionId;
    private UUID userId;
    private Long levelId;
    private String letters;
    private String centerLetter;
    private Integer minScoreToPass;

    @Builder.Default
    private Set<String> foundWords = new HashSet<>();

    @Builder.Default
    private Integer currentScore = 0;

    @Builder.Default
    private String status = "IN_PROGRESS";
}
