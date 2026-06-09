package dev.tferrer.springai.controller;

import dev.tferrer.springai.dto.*;
import dev.tferrer.springai.util.SseUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/v4")
public class ChatControllerV4 {

    private static final Logger log = LoggerFactory.getLogger(ChatControllerV4.class);

    private final ChatClient chatClient;
    private final ObjectMapper objectMapper;

    public ChatControllerV4(ChatClient.Builder builder, ObjectMapper objectMapper) {
        this.chatClient = builder.build();
        this.objectMapper = objectMapper;
    }

    @GetMapping("/models")
    public ModelsResponse models() {
        log.info("GET /v4/models");
        return new ModelsResponse("list", List.of(
                new ModelEntry("qwen3:8b", "model", Instant.now().getEpochSecond(), "ollama")
        ));
    }

    @PostMapping(value = "/chat/completions", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<ServerSentEvent<String>> completions(@RequestBody ChatCompletionRequest request) {
        List<Message> messages = request.messages().stream()
                .map(this::toSpringAiMessage)
                .filter(m -> m != null)
                .toList();

        log.info("POST /v4/chat/completions (stream) - model='{}', {} mensagem(ns)", request.model(), messages.size());

        String id = "chatcmpl-" + UUID.randomUUID();
        long created = Instant.now().getEpochSecond();

        return chatClient.prompt()
                .messages(messages)
                .stream()
                .content()
                .map(token -> SseUtils.toSse(objectMapper, id, created, request.model(), token, null))
                .concatWith(Flux.just(SseUtils.doneEvent()))
                .doOnComplete(() -> log.info("POST /v4/chat/completions (stream) - concluído id={}", id));
    }

    private Message toSpringAiMessage(ChatMessage m) {
        return switch (m.role()) {
            case "system" -> new SystemMessage(m.content());
            case "user" -> new UserMessage(m.content());
            case "assistant" -> new AssistantMessage(m.content());
            default -> null;
        };
    }
}
