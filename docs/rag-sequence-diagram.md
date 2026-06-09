# RAG — Diagrama de Sequência

Comparação entre a implementação manual em Python (`rag.py`) e a implementação com Spring AI + Ollama + Chroma.

---

## rag.py (implementação manual)

```mermaid
sequenceDiagram
    participant Dev as Desenvolvedor
    participant ST as SentenceTransformer<br/>(all-MiniLM-L6-v2)
    participant Mem as Memória<br/>(lista Python)
    participant LLM as LLM<br/>(não integrado)

    Note over Dev,Mem: FASE 1 — Indexação (hardcoded no código)

    Dev->>ST: encode(chunks[])
    ST-->>Mem: vetores_chunks[][]

    Note over Dev,LLM: FASE 2 — Consulta

    Dev->>Dev: input("Digite sua pergunta")
    Dev->>ST: encode(pergunta)
    ST-->>Dev: vetor_pergunta[]

    Dev->>Mem: cosine_similarity(vetor_pergunta, vetores_chunks)
    Mem-->>Dev: similaridades[]

    Dev->>Dev: argsort → top 2 chunks mais relevantes
    Dev->>Dev: monta prompt com contexto

    Note over LLM: LLM não é chamado —<br/>apenas imprime o prompt
    Dev->>LLM: print(prompt) [simulado]
```

---

## Spring AI (implementação com Ollama + Chroma)

```mermaid
sequenceDiagram
    participant App as Spring Boot App
    participant Svc as FatoService
    participant Ollama as Ollama<br/>(qwen3:8b)
    participant Chroma as Chroma<br/>Vector DB
    participant Client as Cliente HTTP

    Note over App,Chroma: FASE 1 — Indexação (VectorStoreInitializer no startup)

    App->>Svc: salvarTodos(fatos[])
    Svc->>Svc: converte Fato → Document(id, texto)
    Svc->>Ollama: POST /api/embed — texto de cada Fato
    Ollama-->>Svc: vetor[] (4096 dimensões)
    Svc->>Chroma: POST /api/v1/collections/fatos/add<br/>(id, vetor, metadata)
    Chroma-->>Svc: 200 OK

    Note over Client,Chroma: FASE 2 — Consulta

    Client->>App: GET /api/fatos/buscar?q="qual é a capital?"
    App->>Svc: buscarSimilares(consulta, topK)
    Svc->>Ollama: POST /api/embed — texto da consulta
    Ollama-->>Svc: vetor_consulta[]
    Svc->>Chroma: POST /api/v1/collections/fatos/query<br/>(vetor_consulta, topK)
    Chroma-->>Svc: documentos mais próximos (cosine similarity)
    Svc-->>App: List<Fato>
    App-->>Client: JSON [{"id":"3","fato":"Brasília é a capital..."}]
```

---

## Comparação lado a lado

| Aspecto | `rag.py` | Spring AI |
|---|---|---|
| **Modelo de embedding** | `all-MiniLM-L6-v2` (local, via sentence-transformers) | `qwen3:8b` (via Ollama) |
| **Vector DB** | Lista Python em memória (volátil) | Chroma (persistente em disco) |
| **Similaridade** | `cosine_similarity` do scikit-learn (manual) | Calculada internamente pelo Chroma |
| **Indexação** | Hardcoded no script | `VectorStoreInitializer` no startup |
| **Consulta** | `input()` no terminal | `GET /api/fatos/buscar?q=...` |
| **LLM** | Não integrado — só imprime o prompt | Disponível via `ChatClient` do Spring AI |
| **Persistência** | Nenhuma — perde ao encerrar | Volume Docker do Chroma |
| **Escalabilidade** | Processo único, não serve múltiplos clientes | API REST, múltiplos clientes simultâneos |

---

## O que ambos têm em comum

O núcleo do RAG é idêntico nos dois casos:

```
texto → [modelo de embedding] → vetor → [busca por cosseno] → chunks relevantes → prompt
```

O `rag.py` implementa cada etapa manualmente para fins didáticos.
O Spring AI encapsula essas etapas em abstrações (`VectorStore`, `EmbeddingModel`) mantendo o mesmo fluxo.
