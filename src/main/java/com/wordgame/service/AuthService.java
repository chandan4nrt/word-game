package com.wordgame.service;

import com.wordgame.dto.request.LoginRequest;
import com.wordgame.dto.request.RegisterRequest;
import com.wordgame.dto.response.AuthResponse;
import com.wordgame.exception.GameException;
import com.wordgame.model.User;
import com.wordgame.repository.UserRepository;
import com.wordgame.security.JwtTokenProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtTokenProvider jwtTokenProvider;

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (userRepository.existsByUsername(request.getUsername())) {
            throw new GameException("Username already taken") {
                @Override
                public HttpStatus getStatus() {
                    return HttpStatus.CONFLICT;
                }
            };
        }
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new GameException("Email already registered") {
                @Override
                public HttpStatus getStatus() {
                    return HttpStatus.CONFLICT;
                }
            };
        }

        User user = User.builder()
                .username(request.getUsername())
                .email(request.getEmail())
                .password(passwordEncoder.encode(request.getPassword()))
                .totalScore(0L)
                .build();
        user = userRepository.save(user);

        String token = jwtTokenProvider.generateToken(
                new UsernamePasswordAuthenticationToken(user.getUsername(), null, java.util.List.of()));

        return AuthResponse.builder()
                .userId(user.getId())
                .username(user.getUsername())
                .token(token)
                .tokenType("Bearer")
                .build();
    }

    public AuthResponse login(LoginRequest request) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.getUsername(), request.getPassword()));

        String token = jwtTokenProvider.generateToken(authentication);

        User user = userRepository.findByUsername(request.getUsername())
                .orElseThrow(() -> new GameException("User not found"));

        return AuthResponse.builder()
                .userId(user.getId())
                .username(user.getUsername())
                .token(token)
                .tokenType("Bearer")
                .build();
    }
}
