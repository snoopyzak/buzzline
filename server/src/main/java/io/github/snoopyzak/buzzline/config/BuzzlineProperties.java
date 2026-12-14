package io.github.snoopyzak.buzzline.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("buzzline")
public record BuzzlineProperties(String jwtSecret, boolean cookieSecure, int maxPlayers) {}
