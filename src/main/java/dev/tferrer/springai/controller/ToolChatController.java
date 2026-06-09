package dev.tferrer.springai.controller;

import dev.tferrer.springai.tools.FatoTools;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/v1/tools")
public class ToolChatController {

    private static final Logger log = LoggerFactory.getLogger(ToolChatController.class);

    private final ChatClient chatClient;
    private final FatoTools fatoTools;

    public ToolChatController(ChatClient.Builder builder, FatoTools fatoTools) {
        this.chatClient = builder.build();
        this.fatoTools = fatoTools;
    }

    @PostMapping("/chat")
    public ToolChatResponse chat(@RequestBody ToolChatRequest request) {
        log.info("POST /v1/tools/chat - pergunta: '{}'", request.pergunta());
        String resposta = chatClient.prompt()
                .user(request.pergunta())
                .tools(fatoTools)
                .call()
                .content();
        log.info("POST /v1/tools/chat - resposta: '{}'", resposta);
        return new ToolChatResponse(resposta);
    }

    public record ToolChatRequest(String pergunta) {}
    public record ToolChatResponse(String resposta) {}
}
