package dev.tferrer.springai.controller;

import com.fasterxml.jackson.annotation.JsonProperty;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import dev.tferrer.springai.tools.FatoTools;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.vectorstore.QuestionAnswerAdvisor;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/v3")
public class ChatControllerV3 {

    private static final Logger log = LoggerFactory.getLogger(ChatControllerV3.class);

    private final ChatClient chatClient;
    private final FatoTools fatoTools;
    private final ObjectMapper objectMapper;

    public ChatControllerV3(ChatClient.Builder builder,
                             VectorStore vectorStore,
                             FatoTools fatoTools,
                             ObjectMapper objectMapper,
                             @Value("${app.rag.enabled:true}") boolean ragEnabled) {
        ChatClient.Builder configured = ragEnabled
                ? builder.defaultAdvisors(QuestionAnswerAdvisor.builder(vectorStore)
                        .searchRequest(SearchRequest.builder().topK(3).build())
                        .build())
                : builder;
        this.chatClient = configured.build();
        this.fatoTools = fatoTools;
        this.objectMapper = objectMapper;
    }

    @GetMapping("/models")
    public ModelsResponse models() {
        log.info("GET /v3/models");
        return new ModelsResponse("list", List.of(
                new Model("qwen3:8b", "model", Instant.now().getEpochSecond(), "ollama")
        ));
    }

    @PostMapping(value = "/chat/completions", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<ServerSentEvent<String>> completions(@RequestBody ChatCompletionRequest request) {
        String userMessage = request.messages().reversed().stream()
                .filter(m -> "user".equals(m.role()))
                .map(Message::content)
                .findFirst()
                .orElse("");

        log.info("POST /v3/chat/completions (stream) - model='{}', mensagem='{}'", request.model(), userMessage);

        String id = "chatcmpl-" + UUID.randomUUID();
        long created = Instant.now().getEpochSecond();

        Flux<ServerSentEvent<String>> tokens = chatClient.prompt()
                .user(userMessage)
                .tools(fatoTools)
                .stream()
                .content()
                .map(token -> toSse(id, created, request.model(), token, null));

        ServerSentEvent<String> done = ServerSentEvent.<String>builder("[DONE]").build();

        return tokens.concatWith(Flux.just(done))
                .doOnComplete(() -> log.info("POST /v3/chat/completions (stream) - concluído id={}", id));
    }

    private ServerSentEvent<String> toSse(String id, long created, String model, String token, String finishReason) {
        ChatCompletionChunk chunk = new ChatCompletionChunk(
                id,
                "chat.completion.chunk",
                created,
                model,
                List.of(new ChunkChoice(0, new DeltaMessage(token), finishReason))
        );
        try {
            return ServerSentEvent.<String>builder(objectMapper.writeValueAsString(chunk)).build();
        } catch (JacksonException e) {
            throw new RuntimeException(e);
        }
    }

    // --- DTOs ---

    public record ChatCompletionRequest(String model, List<Message> messages) {}

    public record Message(String role, String content) {}

    public record ModelsResponse(String object, List<Model> data) {}

    public record Model(
            String id,
            String object,
            long created,
            @JsonProperty("owned_by") String ownedBy
    ) {}

    public record ChatCompletionChunk(
            String id,
            String object,
            long created,
            String model,
            List<ChunkChoice> choices
    ) {}

    public record ChunkChoice(
            int index,
            DeltaMessage delta,
            @JsonProperty("finish_reason") String finishReason
    ) {}

    public record DeltaMessage(String content) {}
}
