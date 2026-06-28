package com.assignment.flashsale.service;

import java.security.SecureRandom;
import org.springframework.stereotype.Component;

@Component
public class NumberGenerator {

    private static final char[] ALPHABET = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ".toCharArray();
    private final SecureRandom random = new SecureRandom();

    public String orderNumber() {
        return "ORD-" + token();
    }

    public String paymentNumber() {
        return "PAY-" + token();
    }

    public String eventId(String prefix) {
        return prefix + "-" + token();
    }

    private String token() {
        char[] chars = new char[12];
        for (int i = 0; i < chars.length; i++) {
            chars[i] = ALPHABET[random.nextInt(ALPHABET.length)];
        }
        return new String(chars);
    }
}
