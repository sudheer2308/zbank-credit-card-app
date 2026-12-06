package com.zbank.rating.service;

import java.math.BigDecimal;
import java.util.Optional;

/** Credit check rules from the use case. Pure functions, no I/O. */
public final class CreditScoreRules {
    static final BigDecimal HIGH_SALARY = new BigDecimal("200000");
    static final BigDecimal LOW_SALARY = new BigDecimal("50000");

    public record ScoreResult(int score, String source) {}

    private CreditScoreRules() {}

    /** If a score is already available return it as is, otherwise calculate from salary and cards held. */
    public static ScoreResult evaluate(Integer existingScore, BigDecimal annualSalary, int existingCards) {
        return Optional.ofNullable(existingScore)
                .map(s -> new ScoreResult(s, "PROVIDED"))
                .orElseGet(() -> new ScoreResult(calculate(annualSalary, existingCards), "CALCULATED"));
    }

    static int calculate(BigDecimal salary, int existingCards) {
        if (existingCards >= 2) return 300;                      // rule i
        if (salary.compareTo(HIGH_SALARY) > 0) return 500;       // rule ii  (> 200000)
        if (salary.compareTo(LOW_SALARY) >= 0) return 150;       // rule iii (50000 .. 200000)
        return 50;                                               // rule iv  (< 50000)
    }
}
