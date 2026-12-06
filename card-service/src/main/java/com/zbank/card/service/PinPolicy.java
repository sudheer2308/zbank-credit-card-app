package com.zbank.card.service;

import java.util.stream.IntStream;

public final class PinPolicy {
    private PinPolicy() {}

    /** Weak = all same digits (1111) or strictly ascending/descending sequence (1234, 4321). */
    public static boolean isWeak(String pin) {
        boolean same = pin.chars().distinct().count() == 1;
        boolean ascending = IntStream.range(1, pin.length()).allMatch(i -> pin.charAt(i) - pin.charAt(i - 1) == 1);
        boolean descending = IntStream.range(1, pin.length()).allMatch(i -> pin.charAt(i) - pin.charAt(i - 1) == -1);
        return same || ascending || descending;
    }
}
