package dev.tferrer.springai.dto;

import java.util.List;

public record ChatCompletionRequest(String model, List<ChatMessage> messages) {}
