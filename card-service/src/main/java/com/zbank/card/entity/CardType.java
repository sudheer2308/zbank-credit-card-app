package com.zbank.card.entity;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Optional;

/** Card allocation rules. Declared highest tier first so findFirst returns the best tier the score qualifies for. */
public enum CardType {
    PLATINUM(500, new BigDecimal("40000"), "530000"),
    GOLD(300, new BigDecimal("20000"), "520000"),
    VISA(150, new BigDecimal("10000"), "410000");

    private final int minScore;
    private final BigDecimal creditLimit;
    private final String binPrefix;

    CardType(int minScore, BigDecimal creditLimit, String binPrefix) {
        this.minScore = minScore;
        this.creditLimit = creditLimit;
        this.binPrefix = binPrefix;
    }

    public int getMinScore() { return minScore; }
    public BigDecimal getCreditLimit() { return creditLimit; }
    public String getBinPrefix() { return binPrefix; }

    /** Empty means no card can be allocated -> additional documents are requested. */
    public static Optional<CardType> forScore(int score) {
        return Arrays.stream(values()).filter(t -> score >= t.minScore).findFirst();
    }
}
