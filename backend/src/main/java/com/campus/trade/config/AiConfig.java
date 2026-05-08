package com.campus.trade.config;

import java.net.http.HttpClient;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AiConfig {

    @Bean
    public DeepSeekSettings deepSeekSettings(
        @Value("${app.ai.deepseek.api-key:}") String apiKey,
        @Value("${app.ai.deepseek.base-url:https://api.deepseek.com}") String baseUrl,
        @Value("${app.ai.deepseek.model:deepseek-chat}") String model,
        @Value("${app.ai.deepseek.temperature:0.3}") double temperature,
        @Value("${app.ai.deepseek.max-tokens:900}") int maxTokens,
        @Value("${app.ai.deepseek.connect-timeout-ms:8000}") int connectTimeoutMs,
        @Value("${app.ai.deepseek.read-timeout-ms:20000}") int readTimeoutMs
    ) {
        return new DeepSeekSettings(
            apiKey,
            baseUrl,
            model,
            temperature,
            maxTokens,
            connectTimeoutMs,
            readTimeoutMs
        );
    }

    @Bean
    public HttpClient deepSeekHttpClient(DeepSeekSettings settings) {
        return HttpClient.newBuilder()
            .connectTimeout(Duration.ofMillis(settings.connectTimeoutMs()))
            .build();
    }

    public record DeepSeekSettings(
        String apiKey,
        String baseUrl,
        String model,
        double temperature,
        int maxTokens,
        int connectTimeoutMs,
        int readTimeoutMs
    ) {
    }
}
