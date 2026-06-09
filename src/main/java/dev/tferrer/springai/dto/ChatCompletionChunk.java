package dev.tferrer.springai.dto;

import java.util.List;

public record ChatCompletionChunk(String id, String object, long created, String model, List<ChunkChoice> choices) {}
