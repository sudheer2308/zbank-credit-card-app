package com.zbank.card.service;

import com.zbank.card.entity.CardType;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;

/** Generates a 16 digit, Luhn-valid card number. */
@Component
public class CardNumberGenerator {
    private final SecureRandom random = new SecureRandom();

    public String generate(CardType type) {
        StringBuilder sb = new StringBuilder(type.getBinPrefix());
        while (sb.length() < 15) sb.append(random.nextInt(10));
        sb.append(luhnCheckDigit(sb.toString()));
        return sb.toString();
    }

    public String generateFirstTimePin() {
        return String.format("%04d", random.nextInt(10_000));
    }

    static int luhnCheckDigit(String partial) {
        int sum = 0;
        boolean doubleIt = true;
        for (int i = partial.length() - 1; i >= 0; i--) {
            int d = partial.charAt(i) - '0';
            if (doubleIt) { d *= 2; if (d > 9) d -= 9; }
            sum += d;
            doubleIt = !doubleIt;
        }
        return (10 - (sum % 10)) % 10;
    }

    public static boolean isLuhnValid(String number) {
        String body = number.substring(0, number.length() - 1);
        return luhnCheckDigit(body) == number.charAt(number.length() - 1) - '0';
    }

    public static String mask(String cardNumber) {
        return "**** **** **** " + cardNumber.substring(cardNumber.length() - 4);
    }
}
