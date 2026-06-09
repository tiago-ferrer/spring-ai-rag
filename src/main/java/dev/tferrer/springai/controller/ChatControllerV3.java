package dev.tferrer.springai.controller;

import dev.tferrer.springai.dto.*;
import dev.tferrer.springai.tools.FatoTools;
import dev.tferrer.springai.util.SseUtils;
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
import tools.jackson.databind.ObjectMapper;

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
                new ModelEntry("qwen3:8b", "model", Instant.now().getEpochSecond(), "ollama")
        ));
    }

    @PostMapping(value = "/chat/completions", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<ServerSentEvent<String>> completions(@RequestBody ChatCompletionRequest request) {
        String userMessage = request.messages().reversed().stream()
                .filter(m -> "user".equals(m.role()))
                .map(ChatMessage::content)
                .findFirst()
                .orElse("");

        log.info("POST /v3/chat/completions (stream) - model='{}', mensagem='{}'", request.model(), userMessage);

        String id = "chatcmpl-" + UUID.randomUUID();
        long created = Instant.now().getEpochSecond();

        return chatClient.prompt()
                .user(userMessage)
                .tools(fatoTools)
                .stream()
                .content()
                .map(token -> SseUtils.toSse(objectMapper, id, created, request.model(), token, null))
                .concatWith(Flux.just(SseUtils.doneEvent()))
                .doOnComplete(() -> log.info("POST /v3/chat/completions (stream) - concluído id={}", id));
    }
}
