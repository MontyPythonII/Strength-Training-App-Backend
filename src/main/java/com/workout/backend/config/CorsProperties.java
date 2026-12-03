package com.workout.backend.config;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

// Origins allowed to call the API from a browser, like https://app.example.com. Empty means none, which suits a frontend served from the same origin as the API
@ConfigurationProperties(prefix = "app.cors")
public record CorsProperties(List<String> allowedOrigins)
{
    // An unset environment variable comes through as one blank entry, so blanks are dropped instead of being treated as an origin
    public CorsProperties
    {
        allowedOrigins = allowedOrigins == null
            ? List.of()
            : allowedOrigins.stream().map(String::trim).filter(origin -> !origin.isEmpty()).toList();
    }
}
