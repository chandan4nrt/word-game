package com.wordgame.util;

import java.util.HashMap;
import java.util.Map;

/**
 * A single node of the dictionary Trie. Children are keyed by uppercase letter.
 */
public class TrieNode {

    private final Map<Character, TrieNode> children = new HashMap<>();
    private boolean endOfWord = false;

    public Map<Character, TrieNode> getChildren() {
        return children;
    }

    public boolean isEndOfWord() {
        return endOfWord;
    }

    public void setEndOfWord(boolean endOfWord) {
        this.endOfWord = endOfWord;
    }
}
