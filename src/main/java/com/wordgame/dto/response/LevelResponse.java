package com.wordgame.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.Set;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LevelResponse {
    private UUID sessionId;
    private Long levelId;
    private Integer levelNumber;
    private String letters;
    private String centerLetter;
    private Integer minScoreToPass;
    private Integer currentScore;
    private Set<String> foundWords;
    private String status;
}
