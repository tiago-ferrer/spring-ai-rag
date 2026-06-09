package dev.tferrer.springai.controller;

import dev.tferrer.springai.dto.*;
import dev.tferrer.springai.tools.FatoTools;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.vectorstore.QuestionAnswerAdvisor;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/v1")
public class ChatController {

    private static final Logger log = LoggerFactory.getLogger(ChatController.class);

    private final ChatClient chatClient;
    private final FatoTools fatoTools;

    public ChatController(ChatClient.Builder builder, VectorStore vectorStore,
                          FatoTools fatoTools,
                          @Value("${app.rag.enabled:true}") boolean ragEnabled) {
        ChatClient.Builder configured = ragEnabled
                ? builder.defaultAdvisors(QuestionAnswerAdvisor.builder(vectorStore).build())
                : builder;
        this.chatClient = configured.build();
        this.fatoTools = fatoTools;
    }

    @GetMapping("/models")
    public ModelsResponse models() {
        log.info("GET /v1/models");
        return new ModelsResponse("list", List.of(
                new ModelEntry("qwen3:8b", "model", Instant.now().getEpochSecond(), "ollama")
        ));
    }

    @PostMapping("/chat/completions")
    public ChatCompletionResponse completions(@RequestBody ChatCompletionRequest request) {
        String userMessage = request.messages().reversed().stream()
                .filter(m -> "user".equals(m.role()))
                .map(ChatMessage::content)
                .findFirst()
                .orElse("");

        log.info("POST /v1/chat/completions - model='{}', mensagem='{}'", request.model(), userMessage);

        String resposta = chatClient.prompt()
                .user(userMessage)
                .tools(fatoTools)
                .call()
                .content();

        log.info("POST /v1/chat/completions - resposta: '{}'", resposta);

        return new ChatCompletionResponse(
                "chatcmpl-" + UUID.randomUUID(),
                "chat.completion",
                Instant.now().getEpochSecond(),
                request.model(),
                List.of(new Choice(0, new ChatMessage("assistant", resposta), "stop"))
        );
    }
}
