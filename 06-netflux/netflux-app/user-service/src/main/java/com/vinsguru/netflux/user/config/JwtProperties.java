package com.vinsguru.netflux.user.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.jwt")
public record JwtProperties(String issuer,
                            String audience,
                            long expirationSeconds) {
}
