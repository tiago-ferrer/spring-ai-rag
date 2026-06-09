package dev.tferrer.springai.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record ModelEntry(String id, String object, long created, @JsonProperty("owned_by") String ownedBy) {}
