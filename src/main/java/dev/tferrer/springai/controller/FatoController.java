package dev.tferrer.springai.controller;

import dev.tferrer.springai.model.Fato;
import dev.tferrer.springai.service.FatoService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/fatos")
public class FatoController {

    private static final Logger log = LoggerFactory.getLogger(FatoController.class);

    private final FatoService fatoService;

    public FatoController(FatoService fatoService) {
        this.fatoService = fatoService;
    }

    @PostMapping
    public ResponseEntity<Void> adicionar(@RequestBody Fato fato) {
        log.info("POST /api/fatos - adicionando fato id={}", fato.id());
        fatoService.salvar(fato);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/buscar")
    public ResponseEntity<List<Fato>> buscar(
            @RequestParam String q,
            @RequestParam(defaultValue = "5") int topK) {
        log.info("GET /api/fatos/buscar - q='{}', topK={}", q, topK);
        List<Fato> resultado = fatoService.buscarSimilares(q, topK);
        log.info("GET /api/fatos/buscar - retornando {} resultado(s)", resultado.size());
        return ResponseEntity.ok(resultado);
    }
}
