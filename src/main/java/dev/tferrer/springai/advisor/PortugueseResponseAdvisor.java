package dev.tferrer.springai.advisor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.AdvisorChain;
import org.springframework.ai.chat.client.advisor.api.BaseAdvisor;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.document.Document;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class PortugueseResponseAdvisor implements BaseAdvisor {

    private static final Logger log = LoggerFactory.getLogger(PortugueseResponseAdvisor.class);

    private static final String INSTRUCAO =
            """
                    ## Tarefa:
                    Responda a entrada do usuário conforme as diretrizes abaixo.
                    
                    ## Diretrizes:
                    - Verifique a lingua origem da pergunta e traduza para português antes de realizar qualquer operação
                    - Mantenha as perguntas concisas, claras e diretamente relacionadas ao(s) tema(s) discutido(s).
                    
                    ## Entrada do usuário:
                    
                    """;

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
        Prompt prompt = request.prompt().augmentSystemMessage(INSTRUCAO);

        log.info("Prompt: \n------- {} \n------\n", prompt.getContents());

        return request.mutate()
                .prompt(prompt)
                .build();
    }

    @Override
    public ChatClientResponse after(ChatClientResponse response, AdvisorChain chain) {
        List<Document> docs = (List<Document>) response.context().get("qa_retrieved_documents");
        if (docs != null) {
            log.info("[RAG] {} documento(s) recuperado(s) do vector store:", docs.size());
            for (int i = 0; i < docs.size(); i++) {
                log.info("[RAG]   [{}] id={} | texto='{}'", i + 1, docs.get(i).getId(), docs.get(i).getText());
            }
        }
        return response;
    }
}
