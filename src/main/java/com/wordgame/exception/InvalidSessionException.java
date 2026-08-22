package com.wordgame.exception;

import org.springframework.http.HttpStatus;

public class InvalidSessionException extends GameException {

    public InvalidSessionException(String message) {
        super(message);
    }

    @Override
    public HttpStatus getStatus() {
        return HttpStatus.CONFLICT;
    }
}
