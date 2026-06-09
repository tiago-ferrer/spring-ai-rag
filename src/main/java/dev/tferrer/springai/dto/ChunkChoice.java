package dev.tferrer.springai.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record ChunkChoice(int index, DeltaMessage delta, @JsonProperty("finish_reason") String finishReason) {}
