package dev.tferrer.springai.dto;

import java.util.List;

public record ModelsResponse(String object, List<ModelEntry> data) {}
