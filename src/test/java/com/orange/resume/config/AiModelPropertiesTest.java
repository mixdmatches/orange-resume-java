package com.orange.resume.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.mock.env.MockEnvironment;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AiModelPropertiesTest {

    @Test
    void bindsServerConfiguredModelCredentials() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty("langchain4j.open-ai.chat-model.api-key", "server-key")
                .withProperty("langchain4j.open-ai.chat-model.base-url", "https://example.test/v1")
                .withProperty("langchain4j.open-ai.chat-model.model-name", "server-model");

        AiModelProperties properties = Binder.get(environment)
                .bind("langchain4j.open-ai.chat-model", AiModelProperties.class)
                .orElseThrow(() -> new IllegalStateException("AI model properties were not bound"));

        assertEquals("server-key", properties.apiKey());
        assertEquals("https://example.test/v1", properties.baseUrl());
        assertEquals("server-model", properties.modelName());
    }
}
