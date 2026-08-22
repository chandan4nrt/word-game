package com.wordgame.util;

/**
 * Simple prefix-tree used to hold the entire English dictionary in memory.
 * insert() is O(L); search() is O(L), where L = word length.
 * Not thread-safe for concurrent writes, but the dictionary is built once at
 * startup ({@code @PostConstruct}) and is read-only afterwards, which is safe
 * for unsynchronized concurrent reads.
 */
public class Trie {

    private final TrieNode root = new TrieNode();
    private int wordCount = 0;

    public void insert(String word) {
        if (word == null || word.isEmpty()) {
            return;
        }
        TrieNode current = root;
        for (int i = 0; i < word.length(); i++) {
            char c = word.charAt(i);
            current = current.getChildren().computeIfAbsent(c, k -> new TrieNode());
        }
        if (!current.isEndOfWord()) {
            current.setEndOfWord(true);
            wordCount++;
        }
    }

    /** True if {@code word} is a complete word in the dictionary. */
    public boolean search(String word) {
        TrieNode node = findNode(word);
        return node != null && node.isEndOfWord();
    }

    /** True if {@code prefix} is the start of at least one word in the dictionary. */
    public boolean startsWith(String prefix) {
        return findNode(prefix) != null;
    }

    public int size() {
        return wordCount;
    }

    private TrieNode findNode(String s) {
        if (s == null || s.isEmpty()) {
            return null;
        }
        TrieNode current = root;
        for (int i = 0; i < s.length(); i++) {
            current = current.getChildren().get(s.charAt(i));
            if (current == null) {
                return null;
            }
        }
        return current;
    }
}
