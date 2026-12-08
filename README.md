# Spring AI in 2026: a production RAG assistant, step by step

Companion code for a 10-part Medium series by [Orlando Burli Junior](https://www.linkedin.com/in/orlando-burli-junior/). The series builds one application, a chat assistant for Brazilian public procurement, with Spring Boot 4.2 and Spring AI 2.1. Its sources will be contracts and notices from PNCP (Portal Nacional de Contratações Públicas) and the text of Lei 14.133/2021.

Each article has a git tag. Check out a tag to get the code as it stood at the end of that part:

```bash
git checkout part-01
```

| Part | Topic | Tag |
| --- | --- | --- |
| 1 | Spring AI in 2026: what changed, and the smallest working app | `part-01` |
| 2 | Foundations on Boot 4: providers, structured output, null safety | `part-02` |
| 3 | Ingestion: PNCP documents and the law into pgvector | `part-03` |
| 4 | Modular RAG: query rewriting, multi-query, reranking | `part-04` |
| 5 | Memory with the Session API | `part-05` |
| 6 | Tools and the agentic loop | `part-06` |
| 7 | The assistant as an MCP server | `part-07` |
| 8 | Evaluation as a deploy gate | `part-08` |
| 9 | Production: tracing, cost, resilience | `part-09` |
| 10 | Multi-agent with A2A and Agent Skills | `part-10` |

## Versions

| Component | Version |
| --- | --- |
| Java | 25 |
| Spring Boot | 4.2.0 |
| Spring AI | 2.1.0 |
| Maven (via wrapper) | 3.9.11 |
| Default model | `qwen3:8b` on Ollama |

## Quick start with Docker (recommended)

You need Docker with Compose v2, `make` and `curl`. Java and Maven run in containers. Run `make` on its own to see every target, the variables it reads and examples.

**Where Ollama runs.** On macOS, `make` uses a native Ollama by default, because Docker Desktop on a Mac has no GPU access and Ollama in a container runs on the CPU only, which is several times slower. Install it from [ollama.com/download](https://ollama.com/download) (or `brew install ollama`) and open the app once; `make start` pulls the model for you. On Linux and Windows, Ollama runs in Docker by default. Override either way with `OLLAMA=native` or `OLLAMA=docker`.

```bash
make doctor                                   # check prerequisites
make start                                    # build and start everything, wait until ready
make ask Q="What is a pregão eletrônico?"     # stream an answer
make ask-json Q="Which law governs public procurement in Brazil?"
make stop                                     # stop (keeps the downloaded model)
make clean                                    # also delete the model volume and target/
```

`make start` makes sure Ollama is up and the model is pulled, then runs `docker compose up --build -d app`. The Compose services:

| Service | What it does |
| --- | --- |
| `app` | Builds and runs the Spring Boot app on port 8080 |
| `ollama` | Local model server on port 11434 (only with `OLLAMA=docker`) |
| `ollama-pull` | Downloads the model once, then exits (only with `OLLAMA=docker`) |

The first start downloads about 5 GB for the default model and can take several minutes. Switching from `OLLAMA=docker` to native? Run `make stop` first so the container frees port 11434. Use `make status` and `make logs SERVICE=app` to see what is running.

## Local development

To run the app on your machine and only Ollama in Docker (faster restarts while you change code), you need Java 25:

```bash
make dev        # starts Ollama, pulls the model, then ./mvnw spring-boot:run
make test       # compile and run tests (no Ollama needed)
make build      # package the jar
make image      # build the Docker image
```

The Maven wrapper downloads Maven 3.9.11 on first use, so you don't need Maven installed. On Windows, without `make`, use `mvnw.cmd` and the `docker compose` commands shown in the Makefile.

## Downloading public contracts from PNCP

The repo includes a worker that downloads contracts from PNCP's public consultation API (`GET https://pncp.gov.br/api/consulta/v1/contratos`). It needs no API key. Part 3 ingests these files into pgvector.

```bash
make contracts                                       # last 7 days up to yesterday
make contracts FROM=2026-11-01 TO=2026-11-07         # a date range, inclusive
make contracts FROM=2026-11-01 TO=2026-11-07 CNPJ=<14-digit CNPJ>   # one agency only
make contracts-local FROM=2026-11-01 TO=2026-11-07   # Maven wrapper instead of Docker
```

The worker writes one file per publication day to `data/pncp/contratos/YYYY-MM-DD.ndjson`, one contract per line, exactly as PNCP returns it (fields such as `numeroControlePNCP`, `orgaoEntidade`, `objetoContrato`, `nomeRazaoSocialFornecedor`, `valorGlobal`, `dataAssinatura`). It requests 500 records per page (the API maximum), retries failed pages with exponential backoff, and pauses between pages. Days that already have a file are skipped, so an interrupted run can be repeated with the same dates. `data/` is in `.gitignore`.

A single day across all of Brazil can hold thousands of contracts, so start with a short range or one agency's CNPJ.

## Configuration

Set variables on the command line (`make start OLLAMA_MODEL=qwen3:4b`) or in `.env`, which `make start` creates from `.env.example` on first run. `make help` lists them all with their current values.

| Variable | Default | Used by |
| --- | --- | --- |
| `OLLAMA_MODEL` | `qwen3:8b` | Compose and the app |
| `OLLAMA` | `native` on macOS, `docker` elsewhere | Where Ollama runs |
| `OLLAMA_THINK` | `false` | Whether thinking models reason before answering |
| `BASE_URL` | `http://localhost:8080` | `make ask`, `make ask-json` |
| `FROM`, `TO` | last 7 days | `make contracts` (`yyyy-MM-dd`) |
| `CNPJ` | empty (all agencies) | `make contracts` |
| `SERVICE` | `app` | `make logs` |

qwen3 is a thinking model: unless told otherwise, it writes out its reasoning before the answer, and `/chat` streams only the answer, so nothing appears until the reasoning ends. The app sets Spring AI's `spring.ai.ollama.chat.think` to `false` so answers start streaming right away. Set `OLLAMA_THINK=true` to compare quality on harder questions.

On a machine without a GPU, a smaller model such as `qwen3:4b` answers faster. To use an NVIDIA GPU, uncomment the `deploy` block in `compose.yaml`.

## Endpoints in part 1

| Method and path | Returns |
| --- | --- |
| `GET /chat?q=...` | The answer streamed as server-sent events |
| `GET /answer?q=...` | JSON with `text` and `sources` fields |

At this stage the model answers from its training data, so some answers will be wrong. Part 3 grounds it in the real documents.

## Project layout

```
.
├── compose.yaml              # Ollama, model download and app
├── Dockerfile                # multi-stage build on JDK 25
├── mvnw, mvnw.cmd, .mvn/     # Maven wrapper
├── Makefile                  # every command; run `make` for help
├── src/main/java/.../chat    # chat endpoints
├── src/main/java/.../pncp    # PNCP contracts download worker
├── src/main/resources/       # application.yaml
└── .github/workflows/        # CI: build, test, Docker image
```

## Troubleshooting

- **Port 11434 or 8080 already in use:** stop the local Ollama or app using it, or change the published port in `compose.yaml`.
- **`ollama-pull` fails:** check the model name in `.env` against the [Ollama library](https://ollama.com/library).
- **Slow answers:** on macOS, use native Ollama (the default; check with `make doctor`). Elsewhere, pick a smaller model or enable the GPU block in `compose.yaml`. Keep `OLLAMA_THINK=false` unless you need the reasoning.
- **`make start` says native Ollama is not running:** open the Ollama app, or use `make start OLLAMA=docker`.
- **Logs:** `make logs` or `make logs SERVICE=ollama`.
