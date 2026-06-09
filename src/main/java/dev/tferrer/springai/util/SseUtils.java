package dev.tferrer.springai.util;

import dev.tferrer.springai.dto.ChatCompletionChunk;
import dev.tferrer.springai.dto.ChunkChoice;
import dev.tferrer.springai.dto.DeltaMessage;
import org.springframework.http.codec.ServerSentEvent;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.util.List;

public class SseUtils {

    private SseUtils() {}

    public static ServerSentEvent<String> toSse(ObjectMapper mapper, String id, long created, String model,
                                                String token, String finishReason) {
        ChatCompletionChunk chunk = new ChatCompletionChunk(
                id, "chat.completion.chunk", created, model,
                List.of(new ChunkChoice(0, new DeltaMessage(token), finishReason))
        );
        try {
            return ServerSentEvent.<String>builder(mapper.writeValueAsString(chunk)).build();
        } catch (JacksonException e) {
            throw new RuntimeException(e);
        }
    }

    public static ServerSentEvent<String> doneEvent() {
        return ServerSentEvent.<String>builder("[DONE]").build();
    }
}
