package com.zbank.card.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** logFirstPin=true prints card number + first-time PIN to the console. Local testing only, default false. */
@ConfigurationProperties(prefix = "card.demo")
public record DemoProperties(boolean logFirstPin) {}
