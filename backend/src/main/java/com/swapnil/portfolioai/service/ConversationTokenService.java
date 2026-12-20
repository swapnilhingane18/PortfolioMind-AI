package com.swapnil.portfolioai.service;

import org.springframework.stereotype.Service;
import org.springframework.util.Assert;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.regex.Pattern;

@Service
public class ConversationTokenService {

    private static final int TOKEN_BYTES = 32;

    private static final String TOKEN_PREFIX = "pm_";

    private static final Pattern TOKEN_PATTERN =
            Pattern.compile("pm_[0-9a-f]{64}");

    private final SecureRandom secureRandom =
            new SecureRandom();

    public String generateToken() {

        byte[] bytes = new byte[TOKEN_BYTES];

        secureRandom.nextBytes(bytes);

        return TOKEN_PREFIX + HexFormat.of().formatHex(bytes);
    }

    public String hashToken(String token) {

        Assert.isTrue(
                isValidToken(token),
                "Invalid conversation token"
        );

        try {

            MessageDigest digest =
                    MessageDigest.getInstance("SHA-256");

            byte[] hash = digest.digest(
                    token.getBytes(StandardCharsets.UTF_8)
            );

            return HexFormat.of().formatHex(hash);

        } catch (NoSuchAlgorithmException ex) {

            throw new IllegalStateException(
                    "SHA-256 is unavailable",
                    ex
            );
        }
    }

    public boolean isValidToken(String token) {

        return token != null
                && TOKEN_PATTERN.matcher(token).matches();
    }
}
