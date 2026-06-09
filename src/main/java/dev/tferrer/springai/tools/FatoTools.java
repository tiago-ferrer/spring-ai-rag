package dev.tferrer.springai.tools;

import dev.tferrer.springai.model.Fato;
import dev.tferrer.springai.service.FatoService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class FatoTools {

    private static final Logger log = LoggerFactory.getLogger(FatoTools.class);

    private final FatoService fatoService;

    public FatoTools(FatoService fatoService) {
        this.fatoService = fatoService;
    }

    @Tool(description = "Adiciona um fato novo à base de conhecimento")
    public String adicionarFato(
            @ToolParam(description = "O fato a ser armazenado") String fato) {
        log.info("[Tool] adicionarFato chamado pelo LLM com: '{}'", fato);
        fatoService.salvar(new Fato(UUID.randomUUID().toString(), fato));
        String confirmacao = "Fato adicionado com sucesso: \"%s\"".formatted(fato);
        log.info("[Tool] adicionarFato concluído: '{}'", confirmacao);
        return confirmacao;
    }
}
