package com.wordgame.exception;

/**
 * Raised for word-submission problems that should NOT bubble up as an HTTP error -
 * the GameController catches these and folds them into a normal 200 OK
 * ValidationResponse with valid=false, per the API spec.
 */
public class WordValidationException extends GameException {

    public WordValidationException(String message) {
        super(message);
    }
}
