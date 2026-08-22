package com.wordgame.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "levels")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Level {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "level_number", nullable = false, unique = true)
    private Integer levelNumber;

    /** All letters available on the board for this level, e.g. "ALIONR". Stored uppercase. */
    @Column(nullable = false, length = 20)
    private String letters;

    /** Optional Spelling-Bee-style required letter that must appear in every valid word. */
    @Column(name = "center_letter", length = 1)
    private String centerLetter;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "level_target_words", joinColumns = @JoinColumn(name = "level_id"))
    @Column(name = "target_word")
    @Builder.Default
    private Set<String> targetWords = new HashSet<>();

    @Column(name = "min_score_to_pass", nullable = false)
    private Integer minScoreToPass;
}
