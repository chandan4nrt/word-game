package com.wordgame.exception;

import org.springframework.http.HttpStatus;

/**
 * Base unchecked exception for all domain-level game errors.
 * Subclasses may override {@link #getStatus()} to control the HTTP response code.
 */
public class GameException extends RuntimeException {

    public GameException(String message) {
        super(message);
    }

    public HttpStatus getStatus() {
        return HttpStatus.BAD_REQUEST;
    }
}
