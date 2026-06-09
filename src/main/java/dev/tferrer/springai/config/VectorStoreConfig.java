package dev.tferrer.springai.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.File;

@Configuration
public class VectorStoreConfig {

    private static final Logger log = LoggerFactory.getLogger(VectorStoreConfig.class);

    @Bean
    public SimpleVectorStore vectorStore(EmbeddingModel embeddingModel,
                                        @Value("${app.vectorstore.path}") String path) {
        SimpleVectorStore store = SimpleVectorStore.builder(embeddingModel).build();
        File file = new File(path);
        if (file.exists()) {
            log.info("Carregando vector store de '{}'", file.getAbsolutePath());
            store.load(file);
        }
        return store;
    }
}
