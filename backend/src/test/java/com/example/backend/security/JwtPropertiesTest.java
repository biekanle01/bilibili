package com.example.backend.security;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class JwtPropertiesTest {

    @Test
    void isSecretStrong_shouldAcceptRandomEnoughSecret() {
        JwtProperties properties = new JwtProperties();
        properties.setSecret("K7mQ2xV9pR4sT8wY1nB6cD3fG5hJ0kLz");

        assertThat(properties.isSecretStrong()).isTrue();
    }

    @Test
    void isSecretStrong_shouldRejectBlankSecret() {
        JwtProperties properties = new JwtProperties();
        properties.setSecret("   ");

        assertThat(properties.isSecretStrong()).isFalse();
    }

    @Test
    void isSecretStrong_shouldRejectShortSecret() {
        JwtProperties properties = new JwtProperties();
        properties.setSecret("short-secret");

        assertThat(properties.isSecretStrong()).isFalse();
    }

    @Test
    void isSecretStrong_shouldRejectRepeatedCharacters() {
        JwtProperties properties = new JwtProperties();
        properties.setSecret("a".repeat(32));

        assertThat(properties.isSecretStrong()).isFalse();
    }
}
