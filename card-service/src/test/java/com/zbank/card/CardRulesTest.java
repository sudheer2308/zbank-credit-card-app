package com.zbank.card;

import com.zbank.card.entity.CardType;
import com.zbank.card.service.CardNumberGenerator;
import com.zbank.card.service.PinPolicy;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class CardRulesTest {

    @Test
    void allocatesCardTypeAndLimitByScore() {
        assertEquals(Optional.of(CardType.PLATINUM), CardType.forScore(500));
        assertEquals(new BigDecimal("40000"), CardType.PLATINUM.getCreditLimit());
        assertEquals(Optional.of(CardType.GOLD), CardType.forScore(300));
        assertEquals(new BigDecimal("20000"), CardType.GOLD.getCreditLimit());
        assertEquals(Optional.of(CardType.VISA), CardType.forScore(150));
        assertEquals(new BigDecimal("10000"), CardType.VISA.getCreditLimit());
    }

    @Test
    void lowScoreMeansAdditionalDocuments() {
        assertTrue(CardType.forScore(50).isEmpty());
        assertTrue(CardType.forScore(149).isEmpty());
    }

    @Test
    void generatesLuhnValidSixteenDigitNumbers() {
        CardNumberGenerator g = new CardNumberGenerator();
        for (CardType t : CardType.values()) {
            String n = g.generate(t);
            assertEquals(16, n.length());
            assertTrue(n.startsWith(t.getBinPrefix()));
            assertTrue(CardNumberGenerator.isLuhnValid(n));
        }
    }

    @Test
    void firstTimePinIsFourDigits() {
        assertTrue(new CardNumberGenerator().generateFirstTimePin().matches("\\d{4}"));
    }

    @Test
    void masksCardNumber() {
        assertEquals("**** **** **** 3456", CardNumberGenerator.mask("1234567812343456"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"1111", "0000", "1234", "4321", "6789"})
    void detectsWeakPins(String pin) {
        assertTrue(PinPolicy.isWeak(pin));
    }

    @ParameterizedTest
    @ValueSource(strings = {"7391", "2580", "1357"})
    void acceptsStrongPins(String pin) {
        assertFalse(PinPolicy.isWeak(pin));
    }
}
