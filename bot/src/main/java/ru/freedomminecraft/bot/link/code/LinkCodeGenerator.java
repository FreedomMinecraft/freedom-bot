package ru.freedomminecraft.bot.link.code;

import java.security.SecureRandom;
import java.util.Objects;
import java.util.random.RandomGenerator;

public class LinkCodeGenerator {
    private final RandomGenerator random;

    public LinkCodeGenerator() {
        this(new SecureRandom());
    }

    public LinkCodeGenerator(RandomGenerator random) {
        this.random = Objects.requireNonNull(random, "random");
    }

    public LinkCode next() {
        StringBuilder sb = new StringBuilder(LinkCode.LENGTH);
        for (int i = 0; i < LinkCode.LENGTH; i++) {
            int index = random.nextInt(LinkCode.ALPHABET.length());
            sb.append(LinkCode.ALPHABET.charAt(index));
        }
        return new LinkCode(sb.toString());
    }
}
