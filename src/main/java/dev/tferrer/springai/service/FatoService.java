package dev.tferrer.springai.service;

import dev.tferrer.springai.model.Fato;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.File;
import java.util.List;
import java.util.Map;

@Service
public class FatoService {

    private static final Logger log = LoggerFactory.getLogger(FatoService.class);

    private final SimpleVectorStore vectorStore;
    private final File vectorStoreFile;

    public FatoService(SimpleVectorStore vectorStore,
                       @Value("${app.vectorstore.path}") String vectorStorePath) {
        this.vectorStore = vectorStore;
        this.vectorStoreFile = new File(vectorStorePath);
    }

    public void salvar(Fato fato) {
        log.info("Salvando fato id={}: '{}'", fato.id(), fato.fato());
        vectorStore.add(List.of(toDocument(fato)));
        vectorStore.save(vectorStoreFile);
        log.info("Fato id={} salvo e persistido em '{}'", fato.id(), vectorStoreFile.getPath());
    }

    public void salvarTodos(List<Fato> fatos) {
        log.info("Salvando {} fatos em lote", fatos.size());
        vectorStore.add(fatos.stream().map(this::toDocument).toList());
        vectorStore.save(vectorStoreFile);
        log.info("{} fatos salvos e persistidos em '{}'", fatos.size(), vectorStoreFile.getPath());
    }

    public List<Fato> buscarSimilares(String consulta, int topK) {
        log.info("Buscando similares para '{}', topK={}", consulta, topK);
        List<Fato> resultado = vectorStore
                .similaritySearch(SearchRequest.builder().query(consulta).topK(topK).build())
                .stream()
                .map(this::toFato)
                .toList();
        log.info("Busca por '{}' retornou {} resultado(s)", consulta, resultado.size());
        return resultado;
    }

    private Document toDocument(Fato fato) {
        log.debug("Convertendo Fato id={} para Document", fato.id());
        return new Document(fato.id(), fato.fato(), Map.of("fato", fato.fato()));
    }

    private Fato toFato(Document doc) {
        log.debug("Convertendo Document id={} para Fato", doc.getId());
        return new Fato(doc.getId(), doc.getText());
    }
}
