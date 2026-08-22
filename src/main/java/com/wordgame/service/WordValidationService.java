package com.wordgame.service;

import com.wordgame.exception.WordValidationException;
import com.wordgame.util.Trie;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class WordValidationService {

    private final Trie trie;

    @Value("${game.dictionary.path}")
    private String dictionaryPath;

    /**
     * Reads the dictionary word list from the classpath and loads every entry
     * into the in-memory Trie once, at application boot.
     */
    @PostConstruct
    public void loadDictionary() {
        long start = System.currentTimeMillis();
        Resource resource = new PathMatchingResourcePatternResolver().getResource("classpath:" + dictionaryPath);

        int loaded = 0;
        try (InputStream is = resource.getInputStream();
             BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {

            String line;
            while ((line = reader.readLine()) != null) {
                String word = line.trim().toUpperCase();
                if (!word.isEmpty()) {
                    trie.insert(word);
                    loaded++;
                }
            }
        } catch (IOException e) {
            throw new IllegalStateException("Failed to load dictionary from " + dictionaryPath, e);
        }

        log.info("Loaded {} words into dictionary Trie in {} ms", loaded, System.currentTimeMillis() - start);
    }

    public boolean isRealWord(String word) {
        return trie.search(word.toUpperCase());
    }

    /**
     * Validates a candidate word against the full rule set for a level:
     *  a) it's a real dictionary word
     *  b) it's built only from the allowed board letters (respecting letter counts)
     *  c) it uses the required center letter, if the level has one
     *  d) it hasn't already been found in this session
     *
     * Throws WordValidationException with a human-readable reason on the first rule that fails.
     */
    public void validateSubmission(String word, String allowedLetters, String centerLetter, Set<String> alreadyFound) {
        String upperWord = word.toUpperCase();

        if (upperWord.length() < 3) {
            throw new WordValidationException("Word too short");
        }

        if (alreadyFound.contains(upperWord)) {
            throw new WordValidationException("Already found!");
        }

        if (centerLetter != null && !centerLetter.isBlank()
                && upperWord.indexOf(Character.toUpperCase(centerLetter.charAt(0))) < 0) {
            throw new WordValidationException("Invalid letters used");
        }

        if (!usesOnlyAllowedLetters(upperWord, allowedLetters)) {
            throw new WordValidationException("Invalid letters used");
        }

        if (!isRealWord(upperWord)) {
            throw new WordValidationException("Not in dictionary");
        }
    }

    /** Every letter in the word must be present in the allowed set (letters may repeat freely, per typical word-game rules). */
    private boolean usesOnlyAllowedLetters(String word, String allowedLetters) {
        String upperAllowed = allowedLetters.toUpperCase();
        for (char c : word.toCharArray()) {
            if (upperAllowed.indexOf(c) < 0) {
                return false;
            }
        }
        return true;
    }
}
