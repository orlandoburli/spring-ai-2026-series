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

You only need Docker with Compose v2. Everything else, including Java, Maven, Ollama and the model, runs in containers.

```bash
./scripts/start.sh
./scripts/ask.sh "What is a pregão eletrônico?"
./scripts/ask.sh --json "Which law governs public procurement in Brazil?"
./scripts/stop.sh            # add --clean to delete the downloaded model
```

`start.sh` runs `docker compose up --build -d`, which starts three services:

| Service | What it does |
| --- | --- |
| `ollama` | Runs the local model server on port 11434 |
| `ollama-pull` | Downloads the model once, then exits |
| `app` | Builds and runs the Spring Boot app on port 8080 |

The first start downloads about 5 GB for the default model and can take several minutes. Later starts reuse the `ollama` volume.

## Local development

To run the app on your machine and only Ollama in Docker (faster restarts while you change code), you need Java 25:

```bash
./scripts/dev.sh
```

It starts Ollama, pulls the model, then runs `./mvnw spring-boot:run`. The Maven wrapper downloads Maven 3.9.11 on first use, so you don't need Maven installed. On Windows use `mvnw.cmd`.

Other useful commands:

```bash
./mvnw verify               # compile and run tests (no Ollama needed)
./mvnw spring-boot:run      # run against an Ollama already on localhost:11434
```

## Downloading public contracts from PNCP

The repo includes a worker that downloads contracts from PNCP's public consultation API (`GET https://pncp.gov.br/api/consulta/v1/contratos`). It needs no API key. Part 3 ingests these files into pgvector.

```bash
./scripts/download-contracts.sh                           # last 7 days up to yesterday
./scripts/download-contracts.sh 2026-11-01 2026-11-07     # a date range, inclusive
./scripts/download-contracts.sh 2026-11-01 2026-11-07 <CNPJ>   # one agency only
./scripts/download-contracts.sh 2026-11-01 2026-11-07 --local  # Maven wrapper instead of Docker
```

The worker writes one file per publication day to `data/pncp/contratos/YYYY-MM-DD.ndjson`, one contract per line, exactly as PNCP returns it (fields such as `numeroControlePNCP`, `orgaoEntidade`, `objetoContrato`, `nomeRazaoSocialFornecedor`, `valorGlobal`, `dataAssinatura`). It requests 500 records per page (the API maximum), retries failed pages with exponential backoff, and pauses between pages. Days that already have a file are skipped, so an interrupted run can be repeated with the same dates. `data/` is in `.gitignore`.

A single day across all of Brazil can hold thousands of contracts, so start with a short range or one agency's CNPJ.

## Configuration

Copy `.env.example` to `.env` to change settings (the scripts do this for you on first run).

| Variable | Default | Used by |
| --- | --- | --- |
| `OLLAMA_MODEL` | `qwen3:8b` | Compose, scripts and the app |
| `BASE_URL` | `http://localhost:8080` | `scripts/ask.sh` |
| `PNCP_FROM`, `PNCP_TO` | last 7 days | PNCP worker (`yyyy-MM-dd`) |
| `PNCP_CNPJ_ORGAO` | empty (all agencies) | PNCP worker |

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
├── scripts/                  # start, dev, ask, stop, download-contracts
├── src/main/java/.../chat    # chat endpoints
├── src/main/java/.../pncp    # PNCP contracts download worker
├── src/main/resources/       # application.yaml
└── .github/workflows/        # CI: build, test, Docker image
```

## Troubleshooting

- **Port 11434 or 8080 already in use:** stop the local Ollama or app using it, or change the published port in `compose.yaml`.
- **`ollama-pull` fails:** check the model name in `.env` against the [Ollama library](https://ollama.com/library).
- **Slow answers:** pick a smaller model, or enable the GPU block in `compose.yaml`.
- **Logs:** `docker compose logs -f app` or `docker compose logs -f ollama`.
