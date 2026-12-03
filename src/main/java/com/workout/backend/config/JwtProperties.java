package com.workout.backend.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

// HS256 needs at least 32 bytes, so a missing or short secret stops startup instead of breaking the first login
@Validated
@ConfigurationProperties(prefix = "app.jwt")
public record JwtProperties(@NotBlank @Size(min = 32) String secret, @NotNull Duration expiry) {}
