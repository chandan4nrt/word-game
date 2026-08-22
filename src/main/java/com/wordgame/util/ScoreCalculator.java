package com.wordgame.util;

/**
 * Pure scoring logic, kept static/stateless so it's trivially unit-testable.
 *
 * Rules:
 *   3-letter word   = 100 pts
 *   4-letter word   = 200 pts
 *   5+ letter word  = 150 pts per letter
 *   Pangram bonus   = +500 pts if the word uses every available letter at least once
 */
public final class ScoreCalculator {

    public static final int THREE_LETTER_POINTS = 100;
    public static final int FOUR_LETTER_POINTS = 200;
    public static final int FIVE_PLUS_PER_LETTER_POINTS = 150;
    public static final int PANGRAM_BONUS = 500;

    private ScoreCalculator() {
    }

    /**
     * @param word          the submitted word, already validated as a real dictionary word
     * @param allowedLetters all letters available on the board for the level (e.g. "ALIONR")
     */
    public static int calculateScore(String word, String allowedLetters) {
        int base = baseScore(word);
        return isPangram(word, allowedLetters) ? base + PANGRAM_BONUS : base;
    }

    public static int baseScore(String word) {
        int length = word.length();
        if (length < 3) {
            return 0;
        }
        if (length == 3) {
            return THREE_LETTER_POINTS;
        }
        if (length == 4) {
            return FOUR_LETTER_POINTS;
        }
        return length * FIVE_PLUS_PER_LETTER_POINTS;
    }

    /** A pangram uses every distinct letter available on the board at least once. */
    public static boolean isPangram(String word, String allowedLetters) {
        if (allowedLetters == null || allowedLetters.isEmpty()) {
            return false;
        }
        String upperWord = word.toUpperCase();
        for (char c : allowedLetters.toUpperCase().toCharArray()) {
            if (upperWord.indexOf(c) < 0) {
                return false;
            }
        }
        return true;
    }
}
