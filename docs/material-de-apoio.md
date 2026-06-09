# Material de Apoio — Spring AI: RAG e Tool Calling

> Projeto: `spring-ai` | Modelo: `qwen3:8b` via Ollama | Framework: Spring AI 2.0.0-M6

---

## Sumário

1. [O problema: LLMs têm memória limitada](#1-o-problema-llms-têm-memória-limitada)
2. [RAG — Retrieval-Augmented Generation](#2-rag--retrieval-augmented-generation)
3. [Tool Calling — Function Calling](#3-tool-calling--function-calling)
4. [Passo a passo: construindo a aplicação](#4-passo-a-passo-construindo-a-aplicação)
5. [Visão geral da arquitetura final](#5-visão-geral-da-arquitetura-final)

---

## 1. O problema: LLMs têm memória limitada

Um Large Language Model (LLM) como o `qwen3:8b` é treinado com bilhões de textos até uma data de corte. Depois disso, ele **não aprende mais nada** — não sabe o que aconteceu ontem, não conhece os dados da sua empresa e não consegue executar ações no seu sistema.

```
Pergunta: "Qual o sorvete preferido de Tiago Ferrer?"
LLM sem contexto: "Não tenho essa informação."  ← correto, mas inútil
```

Para resolver isso, temos duas técnicas complementares:

| Técnica | O que resolve | Como |
|---|---|---|
| **RAG** | LLM não sabe dos *seus* dados | Busca documentos relevantes e injeta no prompt |
| **Tool Calling** | LLM não consegue *agir* no sistema | Expõe métodos Java que o LLM pode invocar |

---

## 2. RAG — Retrieval-Augmented Generation

### O que é

RAG (Geração Aumentada por Recuperação) é uma técnica que **aumenta o prompt** do usuário com documentos relevantes buscados numa base de conhecimento antes de enviar ao LLM.

O LLM não precisa saber de tudo — ele só precisa raciocinar bem sobre o contexto que você fornece.

### Conceitos fundamentais

#### Embedding
Um embedding é a **representação numérica de um texto** como um vetor de centenas de dimensões. Textos com significado parecido ficam próximos nesse espaço vetorial.

```
"Tiago é professor"  →  [0.12, -0.87, 0.34, ...]
"Tiago dá aulas"     →  [0.11, -0.85, 0.36, ...]  ← parecido!
"A lua tem crateras" →  [0.91,  0.23, -0.55, ...]  ← distante
```

#### Vector Store
Um banco de dados especializado em armazenar e buscar por similaridade vetorial. Neste projeto usamos o `SimpleVectorStore` do Spring AI, que persiste em um arquivo JSON (`fatos-vector-store.json`).

### Fluxo de indexação (população da base)

Antes de responder perguntas, os documentos precisam ser indexados:

```mermaid
sequenceDiagram
    participant App as VectorStoreInitializer
    participant ES as EmbeddingModel<br/>(nomic-embed-text)
    participant VS as SimpleVectorStore
    participant FS as fatos-vector-store.json

    App->>App: Cria lista de Fatos
    loop Para cada Fato
        App->>ES: "Tiago Ferrer é professor da FIAP"
        ES-->>App: [0.12, -0.87, 0.34, ...] (vetor 768d)
        App->>VS: add(Document com texto + vetor)
    end
    App->>FS: vectorStore.save(file)
    FS-->>App: ✓ Persistido em disco
```

### Fluxo de consulta (RAG em ação)

```mermaid
sequenceDiagram
    participant U as Usuário
    participant CC as ChatController
    participant QA as QuestionAnswerAdvisor
    participant ES as EmbeddingModel
    participant VS as SimpleVectorStore
    participant LLM as LLM (qwen3:8b)

    U->>CC: POST /v1/chat/completions<br/>{"pergunta": "Quem é Tiago Ferrer?"}

    CC->>QA: chatClient.prompt().user(pergunta)
    Note over QA: O Advisor intercepta antes<br/>de enviar ao LLM

    QA->>ES: embed("Quem é Tiago Ferrer?")
    ES-->>QA: [vetor da pergunta]

    QA->>VS: similaritySearch(vetor, topK=4)
    VS-->>QA: ["Tiago é professor da FIAP",<br/>"Tiago tem 37 anos", ...]

    QA->>QA: Monta prompt aumentado:<br/>"Contexto: [fatos relevantes]\n\nPergunta: Quem é Tiago?"

    QA->>LLM: Prompt aumentado
    LLM-->>QA: "Tiago Ferrer é professor da FIAP,<br/>tem 37 anos e trabalha como..."
    QA-->>CC: resposta
    CC-->>U: {"resposta": "Tiago Ferrer é professor..."}
```

### No código

**`VectorStoreConfig.java`** — cria e carrega o store na inicialização:
```java
@Bean
public SimpleVectorStore vectorStore(EmbeddingModel embeddingModel,
                                     @Value("${app.vectorstore.path}") String path) {
    SimpleVectorStore store = SimpleVectorStore.builder(embeddingModel).build();
    File file = new File(path);
    if (file.exists()) {
        store.load(file);   // ← carrega do disco se já existe
    }
    return store;
}
```

**`ChatController.java`** — ativa o RAG com um Advisor:
```java
ChatClient.Builder configured = ragEnabled
    ? builder.defaultAdvisors(QuestionAnswerAdvisor.builder(vectorStore).build())
    : builder;
this.chatClient = configured.build();
```

O `QuestionAnswerAdvisor` é o responsável por interceptar cada prompt, buscar documentos no vector store e enriquecê-lo automaticamente.

---

## 3. Tool Calling — Function Calling

### O que é

Tool Calling (ou Function Calling) permite que o LLM **tome decisões de chamar métodos Java** do seu sistema. Em vez de apenas gerar texto, o modelo pode agir: persistir dados, consultar APIs, executar cálculos.

O LLM não executa o código — ele gera uma *intenção estruturada* (qual método chamar e com quais argumentos), e o Spring AI executa de verdade.

### Como o LLM "conhece" as tools

Antes de enviar o prompt ao LLM, o Spring AI injeta na requisição uma lista de ferramentas disponíveis com suas descrições. O modelo decide se precisa de alguma delas para responder.

```mermaid
sequenceDiagram
    participant U as Usuário
    participant TC as ToolChatController
    participant SA as Spring AI
    participant LLM as LLM (qwen3:8b)
    participant FT as FatoTools.java
    participant FS as FatoService.java
    participant VS as SimpleVectorStore
    participant Disk as fatos-vector-store.json

    U->>TC: POST /v1/tools/chat<br/>{"pergunta": "Adicione: Tiago ama sorvete de pistache"}

    TC->>SA: chatClient.prompt()<br/>.user(pergunta)<br/>.tools(fatoTools)

    Note over SA: Monta requisição com descrição das tools:<br/>• adicionarFato(fato: string) — "Adiciona um fato..."

    SA->>LLM: Prompt + descrição das tools

    Note over LLM: Analisa a pergunta...<br/>"Preciso chamar adicionarFato!"

    LLM-->>SA: ToolCall: adicionarFato("Tiago ama sorvete de pistache")

    Note over SA: Spring AI intercepta o ToolCall<br/>e executa o método Java

    SA->>FT: adicionarFato("Tiago ama sorvete de pistache")
    FT->>FS: fatoService.salvar(new Fato(uuid, fato))
    FS->>VS: vectorStore.add(document)
    FS->>Disk: vectorStore.save(file)
    Disk-->>FS: ✓
    FS-->>FT: ✓
    FT-->>SA: "Fato adicionado com sucesso: ..."

    SA->>LLM: Resultado da tool

    LLM-->>SA: "Adicionei o fato que Tiago ama sorvete de pistache!"
    SA-->>TC: resposta final
    TC-->>U: {"resposta": "Adicionei o fato..."}
```

### Por que o LLM "fingiu" que adicionou sem a tool?

Sem a tool registrada, o LLM só pode **gerar texto**. Quando você pede "adicione o fato X", ele responde com uma frase confirmando — mas não tem nenhum mecanismo para realmente chamar código Java. É uma alucinação bem-intencionada.

```
Sem tool → LLM: "Claro! Adicionado." ← mentira educada, nada aconteceu
Com tool → LLM: chama adicionarFato() → Spring AI executa → persistido no disco
```

### No código

**`FatoTools.java`** — expõe o método Java ao LLM:
```java
@Component
public class FatoTools {

    @Tool(description = "Adiciona um fato novo à base de conhecimento")
    public String adicionarFato(
            @ToolParam(description = "O fato a ser armazenado") String fato) {
        fatoService.salvar(new Fato(UUID.randomUUID().toString(), fato));
        return "Fato adicionado com sucesso: \"%s\"".formatted(fato);
    }
}
```

- `@Tool` — marca o método como disponível para o LLM, com sua descrição em linguagem natural
- `@ToolParam` — documenta cada parâmetro para o modelo entender o que passar
- O retorno da tool volta ao LLM, que usa para formular a resposta final

**Registro no ChatClient:**
```java
chatClient.prompt()
    .user(pergunta)
    .tools(fatoTools)   // ← registra as tools para esta chamada
    .call()
    .content();
```

---

## 4. Passo a passo: construindo a aplicação

### Pré-requisitos

- Java 21
- Maven
- [Ollama](https://ollama.com) instalado e rodando em `localhost:11434`
- Modelos baixados:
  ```bash
  ollama pull qwen3:8b        # modelo de chat (LLM)
  ollama pull nomic-embed-text  # modelo de embedding
  ```

### Passo 1 — Criar o projeto Spring Boot

Acesse [start.spring.io](https://start.spring.io) e configure:

| Campo | Valor |
|---|---|
| Project | Maven |
| Language | Java |
| Spring Boot | 4.0.x |
| Java | 21 |
| Dependencies | Spring Web |

Adicione manualmente ao `pom.xml`:

```xml
<properties>
    <spring-ai.version>2.0.0-M6</spring-ai.version>
</properties>

<dependencies>
    <!-- Spring AI: Ollama (chat + embedding) -->
    <dependency>
        <groupId>org.springframework.ai</groupId>
        <artifactId>spring-ai-starter-model-ollama</artifactId>
    </dependency>
    <!-- Spring AI: RAG com Vector Store -->
    <dependency>
        <groupId>org.springframework.ai</groupId>
        <artifactId>spring-ai-advisors-vector-store</artifactId>
    </dependency>
</dependencies>

<dependencyManagement>
    <dependencies>
        <dependency>
            <groupId>org.springframework.ai</groupId>
            <artifactId>spring-ai-bom</artifactId>
            <version>${spring-ai.version}</version>
            <type>pom</type>
            <scope>import</scope>
        </dependency>
    </dependencies>
</dependencyManagement>
```

> O repositório de milestones do Spring AI precisa estar declarado no `pom.xml` ou no `settings.xml` do Maven.

### Passo 2 — Configurar o application.properties

```properties
spring.application.name=spring-ai

# Ollama
spring.ai.ollama.base-url=http://localhost:11434
spring.ai.ollama.chat.options.model=qwen3:8b
spring.ai.ollama.embedding.options.model=nomic-embed-text

# Caminho do arquivo do vector store
app.vectorstore.path=./fatos-vector-store.json

# Feature flag para ativar/desativar RAG
app.rag.enabled=true
```

### Passo 3 — Criar o modelo de domínio

```java
// src/main/java/dev/tferrer/springai/model/Fato.java
package dev.tferrer.springai.model;

public record Fato(String id, String fato) {}
```

Um `record` Java é perfeito aqui: imutável, com `equals`, `hashCode` e `toString` gerados automaticamente.

### Passo 4 — Configurar o Vector Store

```java
// src/main/java/dev/tferrer/springai/config/VectorStoreConfig.java
@Configuration
public class VectorStoreConfig {

    @Bean
    public SimpleVectorStore vectorStore(EmbeddingModel embeddingModel,
                                         @Value("${app.vectorstore.path}") String path) {
        SimpleVectorStore store = SimpleVectorStore.builder(embeddingModel).build();
        File file = new File(path);
        if (file.exists()) {
            store.load(file); // carrega fatos já persistidos
        }
        return store;
    }
}
```

O `EmbeddingModel` é injetado automaticamente pelo Spring AI — ele usa o `nomic-embed-text` configurado no `application.properties`.

### Passo 5 — Criar o FatoService

O serviço encapsula as operações no vector store e garante que cada escrita seja persistida em disco:

```java
// src/main/java/dev/tferrer/springai/service/FatoService.java
@Service
public class FatoService {

    private final SimpleVectorStore vectorStore;
    private final File vectorStoreFile;

    public FatoService(SimpleVectorStore vectorStore,
                       @Value("${app.vectorstore.path}") String path) {
        this.vectorStore = vectorStore;
        this.vectorStoreFile = new File(path);
    }

    public void salvar(Fato fato) {
        vectorStore.add(List.of(toDocument(fato)));
        vectorStore.save(vectorStoreFile); // ← persiste imediatamente
    }

    public void salvarTodos(List<Fato> fatos) {
        vectorStore.add(fatos.stream().map(this::toDocument).toList());
        vectorStore.save(vectorStoreFile);
    }

    public List<Fato> buscarSimilares(String consulta, int topK) {
        return vectorStore
            .similaritySearch(SearchRequest.builder().query(consulta).topK(topK).build())
            .stream().map(this::toFato).toList();
    }

    private Document toDocument(Fato fato) {
        return new Document(fato.id(), fato.fato(), Map.of("fato", fato.fato()));
    }

    private Fato toFato(Document doc) {
        return new Fato(doc.getId(), doc.getText());
    }
}
```

> **Armadilha comum**: chamar `vectorStore.add()` sem chamar `vectorStore.save()` em seguida. Os dados ficam na memória e somem ao reiniciar a aplicação.

### Passo 6 — Popular a base na inicialização

```java
// src/main/java/dev/tferrer/springai/config/VectorStoreInitializer.java
@Component
public class VectorStoreInitializer implements ApplicationRunner {

    @Override
    public void run(ApplicationArguments args) throws InterruptedException {
        File file = new File(vectorStorePath);

        if (file.exists()) {
            log.info("Vector store já existe, ignorando inicialização.");
            return; // ← não repovoar se já foi criado
        }

        List<Fato> fatos = List.of(
            new Fato("1", "Tiago Ferrer é professor da FIAP"),
            new Fato("2", "Tiago Ferrer tem 37 anos"),
            new Fato("3", "Tiago Ferrer trabalha como desenvolvedor e professor"),
            new Fato("4", "Tiago Ferrer leciona matérias de Java para FIAP"),
            new Fato("5", "Tiago Ferrer é professor da FIAP desde 2023")
        );

        // Ollama pode demorar para iniciar — tentativas com retry
        for (int i = 1; i <= MAX_TENTATIVAS; i++) {
            try {
                fatoService.salvarTodos(fatos);
                return;
            } catch (Exception e) {
                log.warn("Tentativa {}/{} falhou. Aguardando...", i, MAX_TENTATIVAS);
                Thread.sleep(INTERVALO_MS);
            }
        }
    }
}
```

### Passo 7 — Criar o endpoint de chat com RAG

```java
// src/main/java/dev/tferrer/springai/controller/ChatController.java
@RestController
@RequestMapping("/v1")
public class ChatController {

    private final ChatClient chatClient;
    private final FatoTools fatoTools;

    public ChatController(ChatClient.Builder builder, VectorStore vectorStore,
                          FatoTools fatoTools,
                          @Value("${app.rag.enabled:true}") boolean ragEnabled) {
        ChatClient.Builder configured = ragEnabled
            ? builder.defaultAdvisors(QuestionAnswerAdvisor.builder(vectorStore).build())
            : builder;
        this.chatClient = configured.build();
        this.fatoTools = fatoTools;
    }

    @PostMapping("/chat/completions")
    public ChatCompletionResponse completions(@RequestBody ChatCompletionRequest request) {
        String userMessage = /* extrai última mensagem do usuário */;

        String resposta = chatClient.prompt()
            .user(userMessage)
            .tools(fatoTools)       // ← Tool Calling habilitado
            .call()
            .content();             // ← RAG aplicado pelo Advisor

        return new ChatCompletionResponse(/* ... */);
    }
}
```

Este endpoint combina RAG e Tool Calling ao mesmo tempo:
- O `QuestionAnswerAdvisor` adiciona contexto relevante antes de enviar ao LLM
- O `.tools(fatoTools)` permite que o LLM chame `adicionarFato()` quando necessário

### Passo 8 — Criar a Tool

```java
// src/main/java/dev/tferrer/springai/tools/FatoTools.java
@Component
public class FatoTools {

    private final FatoService fatoService;

    @Tool(description = "Adiciona um fato novo à base de conhecimento")
    public String adicionarFato(
            @ToolParam(description = "O fato a ser armazenado") String fato) {
        fatoService.salvar(new Fato(UUID.randomUUID().toString(), fato));
        return "Fato adicionado com sucesso: \"%s\"".formatted(fato);
    }
}
```

### Passo 9 — Criar o endpoint REST direto para fatos

Para operações diretas (sem LLM), um endpoint REST convencional:

```java
// src/main/java/dev/tferrer/springai/controller/FatoController.java
@RestController
@RequestMapping("/api/fatos")
public class FatoController {

    @PostMapping
    public ResponseEntity<Void> adicionar(@RequestBody Fato fato) {
        fatoService.salvar(fato);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/buscar")
    public ResponseEntity<List<Fato>> buscar(@RequestParam String q,
                                              @RequestParam(defaultValue = "5") int topK) {
        return ResponseEntity.ok(fatoService.buscarSimilares(q, topK));
    }
}
```

### Testando

```bash
# 1. Verificar que o app subiu
curl http://localhost:8080/v1/models

# 2. Perguntar sobre um fato existente (RAG responde)
curl -X POST http://localhost:8080/v1/chat/completions \
  -H "Content-Type: application/json" \
  -d '{"model":"qwen3:8b","messages":[{"role":"user","content":"Quem é Tiago Ferrer?"}]}'

# 3. Adicionar um fato via linguagem natural (Tool Calling)
curl -X POST http://localhost:8080/v1/chat/completions \
  -H "Content-Type: application/json" \
  -d '{"model":"qwen3:8b","messages":[{"role":"user","content":"Adicione o fato: Tiago ama sorvete de pistache"}]}'

# 4. Verificar que o fato foi persistido
grep "pistache" fatos-vector-store.json

# 5. Perguntar sobre o fato recém-adicionado
curl -X POST http://localhost:8080/v1/chat/completions \
  -H "Content-Type: application/json" \
  -d '{"model":"qwen3:8b","messages":[{"role":"user","content":"Qual o sorvete preferido de Tiago Ferrer?"}]}'
```

---

## 5. Visão geral da arquitetura final

```mermaid
graph TB
    subgraph Cliente
        U[Usuário / Open WebUI]
    end

    subgraph "Spring Boot Application"
        CC["ChatController<br/>/v1/chat/completions"]
        TC["ToolChatController<br/>/v1/tools/chat"]
        FC["FatoController<br/>/api/fatos"]
        FT["FatoTools<br/>@Tool adicionarFato"]
        FS["FatoService"]
        QA["QuestionAnswerAdvisor<br/>(RAG)"]
    end

    subgraph "Persistência"
        VS["SimpleVectorStore<br/>(memória)"]
        JSON[("fatos-vector-store.json")]
    end

    subgraph "Ollama (local)"
        LLM["qwen3:8b<br/>(chat)"]
        EMB["nomic-embed-text<br/>(embedding)"]
    end

    U -->|pergunta / comando| CC
    U -->|tool chat| TC
    U -->|REST direto| FC

    CC --> QA
    QA -->|embed query| EMB
    EMB -->|vetor| QA
    QA -->|busca similar| VS
    VS -->|fatos relevantes| QA
    QA -->|prompt aumentado + tools| LLM

    CC --> FT
    TC --> FT

    LLM -->|ToolCall: adicionarFato| FT
    FT --> FS
    FC --> FS
    FS --> VS
    FS -->|save| JSON
    VS -->|load na inicialização| JSON

    LLM -->|resposta final| CC
    LLM -->|resposta final| TC
```

### Resumo dos papéis

| Componente | Responsabilidade |
|---|---|
| `ChatController` | Endpoint compatível com OpenAI API; orquestra RAG + Tool Calling |
| `ToolChatController` | Endpoint simplificado só com Tool Calling |
| `FatoController` | CRUD REST direto, sem LLM |
| `QuestionAnswerAdvisor` | Intercepta o prompt, busca fatos similares e os injeta como contexto |
| `FatoTools` | Expõe `adicionarFato` ao LLM via `@Tool` |
| `FatoService` | Camada de serviço: persiste no `SimpleVectorStore` e salva no disco |
| `VectorStoreConfig` | Cria o bean do vector store e carrega o arquivo na inicialização |
| `VectorStoreInitializer` | Popula a base com fatos iniciais na primeira execução |

---

## Conceitos-chave para fixar

```
RAG = Busca documentos relevantes → injeta no prompt → LLM responde com contexto
Tool Calling = LLM decide chamar método Java → Spring AI executa → resultado volta ao LLM
Embedding = texto transformado em vetor numérico para busca por similaridade
Vector Store = banco de dados que busca por proximidade de vetores, não por palavras exatas
```
