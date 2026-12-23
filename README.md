# Spring AI in 2026: a production RAG assistant, step by step

Companion code for a 10-part Medium series by [Orlando Burli Junior](https://www.linkedin.com/in/orlando-burli-junior/). The series builds one application, a chat assistant for Brazilian public procurement, with Spring Boot 4.2 and Spring AI 2.1. Its sources will be contracts and notices from PNCP (Portal Nacional de Contratações Públicas) and the text of Law 14.133/2021.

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
| Default model | `deepseek-v4.1-flash` on [OpenCode](https://opencode.ai) |

## Quick start with Docker (recommended)

You need Docker with Compose v2, `make`, `curl` and an OpenCode API key. Java and Maven run in containers, and the model runs at OpenCode, so you need no GPU and no model download. Run `make` on its own to see every target, the variables it reads and examples.

**Get a key.** OpenCode serves dozens of models (DeepSeek, Kimi, Qwen, Claude, Gemini, ...) behind one OpenAI-compatible API. Sign in at [opencode.ai/console](https://opencode.ai/console), open the **API** tab, click **Create API key** and add a few dollars of balance. The default model is one of the cheapest (list price $0.30 per million input tokens and $1.20 per million output tokens), so a question in part 1 costs a fraction of a cent. OpenCode's free models only work inside the OpenCode client, so the app needs a paid model.

```bash
make doctor                                   # check prerequisites and the key
make start                                    # creates .env on first run; put OPENCODE_API_KEY there
make ask Q="What are the types of public tender?"     # stream an answer
make ask-json Q="Which law governs public procurement in Brazil?"
make stop                                     # stop the app
make clean                                    # also delete target/
```

`make start` checks that `OPENCODE_API_KEY` is set, then runs `docker compose up --build -d app`. The first start builds the image and takes a few minutes. Use `make status` and `make logs` to see what is running.

**Other providers.** The app uses Spring AI's OpenAI starter with OpenCode's base URL, so any OpenAI-compatible endpoint works: set `OPENCODE_BASE_URL` and `OPENCODE_MODEL` in `.env` (for example `https://api.openai.com/v1`, or a local Ollama at `http://host.docker.internal:11434/v1`).

## Local development

To run the app on your machine (faster restarts while you change code), you need Java 25:

```bash
make dev        # ./mvnw spring-boot:run with the key from .env
make test       # compile and run tests (no API key needed)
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

The worker writes one file per publication day to `data/pncp/contracts/YYYY-MM-DD.ndjson`, one contract per line, exactly as PNCP returns it (fields such as `numeroControlePNCP`, `orgaoEntidade`, `objetoContrato`, `nomeRazaoSocialFornecedor`, `valorGlobal`, `dataAssinatura`). It requests 500 records per page (the API maximum), retries failed pages with exponential backoff, and pauses between pages. Days that already have a file are skipped, so an interrupted run can be repeated with the same dates. `data/` is in `.gitignore`.

A single day across all of Brazil can hold thousands of contracts, so start with a short range or one agency's CNPJ.

## Configuration

Set variables on the command line (`make start OPENCODE_MODEL=kimi-k3`) or in `.env`, which `make start` creates from `.env.example` on first run. `make help` lists them all with their current values.

| Variable | Default | Used by |
| --- | --- | --- |
| `OPENCODE_API_KEY` | none (required) | Compose and the app |
| `OPENCODE_MODEL` | `deepseek-v4.1-flash` | Compose and the app |
| `OPENCODE_BASE_URL` | `https://opencode.ai/inference/openai/v1` | Compose and the app |
| `BASE_URL` | `http://localhost:8080` | `make ask`, `make ask-json` |
| `FROM`, `TO` | last 7 days | `make contracts` (`yyyy-MM-dd`) |
| `CNPJ` | empty (all agencies) | `make contracts` |
| `SERVICE` | `app` | `make logs` |

Any chat model ID from the console's API tab works. The key stays in `.env`, which is in `.gitignore`.

## Endpoints in part 1

| Method and path | Returns |
| --- | --- |
| `GET /chat?q=...` | The answer streamed as server-sent events |
| `GET /answer?q=...` | JSON with `text` and `sources` fields |

At this stage the model answers from its training data, so some answers will be wrong. Part 3 grounds it in the real documents.

## Project layout

```
.
├── compose.yaml              # app and PNCP worker
├── Dockerfile                # multi-stage build on JDK 25
├── mvnw, mvnw.cmd, .mvn/     # Maven wrapper
├── Makefile                  # every command; run `make` for help
├── src/main/java/.../chat    # chat endpoints
├── src/main/java/.../pncp    # PNCP contracts download worker
├── src/main/resources/       # application.yaml
└── .github/workflows/        # CI: build, test, Docker image
```

## Troubleshooting

- **`OPENCODE_API_KEY is not set`:** create a key in the console's API tab and put it in `.env`.
- **HTTP 402 "Your balance is empty":** add balance in the console (Billing). Chat models are billed from the balance, not from an OpenCode Go subscription.
- **HTTP 401:** the key is wrong or was revoked; create a new one.
- **Port 8080 already in use:** stop the other app or change the published port in `compose.yaml`.
- **Logs:** `make logs`.
