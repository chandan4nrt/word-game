package com.wordgame.config;

import com.wordgame.util.Trie;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class TrieConfig {

    /**
     * Single shared Trie instance for the whole application. It starts empty;
     * WordValidationService populates it from the dictionary file via @PostConstruct
     * before any request can reach it.
     */
    @Bean
    public Trie dictionaryTrie() {
        return new Trie();
    }
}
