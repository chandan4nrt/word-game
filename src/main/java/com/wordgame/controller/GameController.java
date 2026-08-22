package com.wordgame.controller;

import com.wordgame.dto.request.ValidateWordRequest;
import com.wordgame.dto.response.LevelResponse;
import com.wordgame.dto.response.ValidationResponse;
import com.wordgame.service.GameService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/game")
@RequiredArgsConstructor
public class GameController {

    private final GameService gameService;

    @PostMapping("/session/start")
    public ResponseEntity<LevelResponse> startSession(@RequestParam Long levelId, Authentication authentication) {
        LevelResponse response = gameService.startSession(authentication.getName(), levelId);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/validate")
    public ResponseEntity<ValidationResponse> validateWord(@Valid @RequestBody ValidateWordRequest request,
                                                             Authentication authentication) {
        ValidationResponse response = gameService.validateWord(request, authentication.getName());
        // Per spec, both successful and failed validations return 200 OK with a valid/invalid payload.
        return ResponseEntity.ok(response);
    }
}
