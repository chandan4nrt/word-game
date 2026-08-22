package com.wordgame.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ValidationResponse {
    private boolean valid;
    private String message;
    private int scoreGained;
    private int totalSessionScore;
    private boolean isPangram;
    private boolean levelCompleted;
}
