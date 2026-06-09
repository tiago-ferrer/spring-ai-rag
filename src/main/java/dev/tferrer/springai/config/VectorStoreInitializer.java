package dev.tferrer.springai.config;

import dev.tferrer.springai.model.Fato;
import dev.tferrer.springai.service.FatoService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.io.File;
import java.util.List;

@Component
public class VectorStoreInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(VectorStoreInitializer.class);
    private static final int MAX_TENTATIVAS = 12;
    private static final long INTERVALO_MS = 15_000;

    private final FatoService fatoService;
    private final SimpleVectorStore vectorStore;
    private final String vectorStorePath;

    public VectorStoreInitializer(FatoService fatoService,
                                  SimpleVectorStore vectorStore,
                                  @Value("${app.vectorstore.path}") String vectorStorePath) {
        this.fatoService = fatoService;
        this.vectorStore = vectorStore;
        this.vectorStorePath = vectorStorePath;
    }

    @Override
    public void run(ApplicationArguments args) throws InterruptedException {
        File file = new File(vectorStorePath);

        if (file.exists()) {
            log.info("Vector store já carregado de '{}', ignorando inicialização.", file.getAbsolutePath());
            return;
        }

        List<Fato> fatos = List.of(
            new Fato("1", "Tiago Ferrer é professor da FIAP"),
            new Fato("2", "Tiago Ferrer tem 37 anos"),
            new Fato("3", "Tiago Ferrer trabalha como desenvolvedor de software e professor"),
            new Fato("4", "Tiago Ferrer leciona materias de JAVA para FIAP"),
            new Fato("5", "Tiago Ferrer é professor da FIAP desde 2023")
        );

        for (int tentativa = 1; tentativa <= MAX_TENTATIVAS; tentativa++) {
            try {
                log.info("Populando vector store ({}/{})...", tentativa, MAX_TENTATIVAS);
                fatoService.salvarTodos(fatos);
                vectorStore.save(file);
                log.info("Vector store salvo em '{}'.", file.getAbsolutePath());
                return;
            } catch (Exception e) {
                log.warn("Tentativa {}/{} falhou: {}. Aguardando {}s...",
                        tentativa, MAX_TENTATIVAS, e.getMessage(), INTERVALO_MS / 1000);
                if (tentativa < MAX_TENTATIVAS) {
                    Thread.sleep(INTERVALO_MS);
                }
            }
        }

        log.error("Não foi possível inicializar o vector store após {} tentativas.", MAX_TENTATIVAS);
    }
}
