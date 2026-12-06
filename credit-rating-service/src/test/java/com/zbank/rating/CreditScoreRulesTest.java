package com.zbank.rating;

import com.zbank.rating.service.CreditScoreRules;
import com.zbank.rating.service.CreditScoreRules.ScoreResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CreditScoreRulesTest {

    @Test
    void returnsExistingScoreAsIs() {
        ScoreResult r = CreditScoreRules.evaluate(720, new BigDecimal("10000"), 5);
        assertEquals(720, r.score());
        assertEquals("PROVIDED", r.source());
    }

    @ParameterizedTest
    @CsvSource({
            "250000, 0, 500",   // > 200000
            "200001, 1, 500",
            "200000, 0, 150",   // boundary falls in the 50k-200k band
            "100000, 1, 150",
            "50000,  0, 150",   // boundary
            "49999,  0, 50",    // < 50000
            "10000,  1, 50",
            "250000, 2, 300",   // 2+ cards wins over salary
            "10000,  3, 300"
    })
    void calculatesScoreFromSalaryAndCards(String salary, int cards, int expected) {
        ScoreResult r = CreditScoreRules.evaluate(null, new BigDecimal(salary), cards);
        assertEquals(expected, r.score());
        assertEquals("CALCULATED", r.source());
    }
}
