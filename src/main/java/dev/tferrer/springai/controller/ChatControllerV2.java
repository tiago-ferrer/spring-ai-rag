package dev.tferrer.springai.controller;

import dev.tferrer.springai.advisor.PortugueseResponseAdvisor;
import dev.tferrer.springai.dto.*;
import dev.tferrer.springai.tools.FatoTools;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.vectorstore.QuestionAnswerAdvisor;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/v2")
public class ChatControllerV2 {

    private static final Logger log = LoggerFactory.getLogger(ChatControllerV2.class);

    private final ChatClient chatClient;
    private final FatoTools fatoTools;

    public ChatControllerV2(ChatClient.Builder builder,
                             VectorStore vectorStore,
                             FatoTools fatoTools,
                             PortugueseResponseAdvisor portugueseAdvisor,
                             @Value("${app.rag.enabled:true}") boolean ragEnabled) {
        ChatClient.Builder configured = builder.defaultAdvisors(portugueseAdvisor);
        if (ragEnabled) {
            configured = configured.defaultAdvisors(QuestionAnswerAdvisor.builder(vectorStore)
                    .searchRequest(SearchRequest.builder().topK(3).build()).build());
        }
        this.chatClient = configured.build();
        this.fatoTools = fatoTools;
    }

    @GetMapping("/models")
    public ModelsResponse models() {
        log.info("GET /v2/models");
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

        log.info("POST /v2/chat/completions - model='{}', mensagem='{}'", request.model(), userMessage);

        String resposta = chatClient.prompt()
                .user(userMessage)
                .tools(fatoTools)
                .call()
                .content();

        log.info("POST /v2/chat/completions - resposta: '{}'", resposta);

        return new ChatCompletionResponse(
                "chatcmpl-" + UUID.randomUUID(),
                "chat.completion",
                Instant.now().getEpochSecond(),
                request.model(),
                List.of(new Choice(0, new ChatMessage("assistant", resposta), "stop"))
        );
    }
}
