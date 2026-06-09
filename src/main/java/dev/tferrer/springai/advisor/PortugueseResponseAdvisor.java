package dev.tferrer.springai.advisor;

import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.AdvisorChain;
import org.springframework.ai.chat.client.advisor.api.BaseAdvisor;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;

@Component
public class PortugueseResponseAdvisor implements BaseAdvisor {

    private static final String INSTRUCAO =
            "Verifique a lingua origem da pergunta e traduza para português antes de realizar qualquer operação. Caso não tenha informações suficientes para responder em português 'Informações insuficientes'";

    @Override
    public String getName() {
        return "PortugueseResponseAdvisor";
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }

    @Override
    public ChatClientRequest before(ChatClientRequest request, AdvisorChain chain) {
        return request.mutate()
                .prompt(request.prompt().augmentSystemMessage(INSTRUCAO))
                .build();
    }

    @Override
    public ChatClientResponse after(ChatClientResponse response, AdvisorChain chain) {
        return response;
    }
}
