package com.plantrue.example.fmos.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "fmos.mqtt")
public record MqttProperties(String host, int port) {
}
