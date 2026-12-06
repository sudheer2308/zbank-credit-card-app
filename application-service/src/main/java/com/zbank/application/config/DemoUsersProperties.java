package com.zbank.application.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/** Demo user store (from config / env). Replace with a real identity provider in production. */
@ConfigurationProperties(prefix = "security.demo")
public record DemoUsersProperties(List<DemoUser> users) {
    public record DemoUser(String username, String password, String role) {}
}
