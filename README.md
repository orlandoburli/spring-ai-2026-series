# Spring AI in 2026: a production RAG assistant, step by step

Companion code for a 10-part Medium series by [Orlando Burli Junior](https://www.linkedin.com/in/orlando-burli-junior/). The series builds one application, a chat assistant for Brazilian public procurement, with Spring Boot 4.2 and Spring AI 2.1. Its sources are contracts from PNCP (Portal Nacional de Contratações Públicas), Brazilian Law 14.133/2021 and the norms around it.

Each article has a git tag. Check out a tag to get the code as it stood at the end of that part:

```bash
git checkout part-03
```

| Part | Article | Tag |
| --- | --- | --- |
| 1 | [Spring AI in 2026, Part 1: What Changed and Why Java Teams Should Care](https://blog.orlandoburli.com.br/spring-ai-in-2026-what-changed-and-why-java-teams-should-care-5a40d0a3fa47) | `part-01` |
| 2 | [Spring AI in 2026, Part 2: Foundations on Boot 4](https://blog.orlandoburli.com.br/foundations-on-boot-4-one-chatclient-many-models-validated-output-0a07def86274) | `part-02` |
| 3 | [Spring AI in 2026, Part 3: Ingestion into pgvector](https://blog.orlandoburli.com.br/spring-ai-in-2026-part-3-ingestion-into-pgvector-a66dd979b8af) | `part-03` |
| 4 | [Spring AI in 2026, Part 4: Modular RAG](https://blog.orlandoburli.com.br/spring-ai-in-2026-part-4-modular-rag-79594fa2c090) | `part-04` |
| 5 | [Spring AI in 2026, Part 5: Memory with the Session API](https://blog.orlandoburli.com.br/spring-ai-in-2026-part-5-memory-with-the-session-api-53ef1f2041a9) | `part-05` |
| 6 | [Spring AI in 2026, Part 6: Tools and the agentic loop](https://blog.orlandoburli.com.br/spring-ai-in-2026-part-6-tools-and-the-agentic-loop-42b2152509c6) | `part-06` |
| 7 | [Spring AI in 2026, Part 7: Guardrails](https://blog.orlandoburli.com.br/spring-ai-in-2026-part-7-guardrails-1e220c78f661) | `part-07` |
| 8 | [Spring AI in 2026, Part 8: Evaluation as a deploy gate](https://blog.orlandoburli.com.br/spring-ai-in-2026-part-8-evaluation-as-a-deploy-gate-49cf25436c9b) | `part-08` |
| 9 | [Spring AI in 2026, Part 9: Production](https://blog.orlandoburli.com.br/spring-ai-in-2026-part-9-production-977538cd9f60) | `part-09` |
| 10 | [Spring AI in 2026, Part 10: MCP and A2A](https://blog.orlandoburli.com.br/spring-ai-in-2026-part-10-mcp-and-a2a-a08aae0cacac) | `part-10` |

All published parts are collected in the [Spring AI in 2026 list](https://medium.com/@orlando.burli/list/spring-ai-in-2026-0efb31832e2f) on Medium.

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
make contracts FROM=2026-11-02 TO=2026-11-02  # download one day of PNCP contracts
make law                                      # download Brazilian Law 14.133/2021 and the other norms
make ingest                                   # embed all of it into pgvector
make backfill                                 # only for files ingested before part 6
make ask Q="What are the types of public tender?"     # stream an answer
make ask-json Q="Which law governs public procurement in Brazil?"
make compare                                  # measure retrieval (needs Java 25, see part 4)
make stop                                     # stop the app
make clean                                    # also delete target/
```

**Follow-up questions.** The app remembers the conversation, and `make ask` and `make ask-json` keep its id in `.session`. These three questions run as one conversation:

```bash
make new-session
make ask-json Q="Up to what amount can a city hall buy without a public tender in 2026?"
make ask-json Q="And for public works?"
make ask-json Q="Which article of the law covers that?"
```

`make start` checks that `OPENCODE_API_KEY` is set, then runs `docker compose up --build -d app`, which also starts PostgreSQL with pgvector. The first start builds the image and takes a few minutes. Use `make status` and `make logs` to see what is running.

**OpenCode Go or balance.** From part 8 the default base URL is the [Go subscription](https://opencode.ai/docs/go/)'s. OpenCode describes Go as designed for coding agents and monitors its traffic, so check that your use fits its terms. To pay from a balance instead, set `OPENCODE_BASE_URL=https://opencode.ai/inference/openai/v1` in `.env`. After changing the embedding model, run `make ingest`: every file is embedded again, and until then searches return poor matches.

**Other providers.** The app uses Spring AI's OpenAI starter with OpenCode's base URL, so any OpenAI-compatible endpoint works (see the note on strict schemas in part 2): set `OPENCODE_BASE_URL` and `OPENCODE_MODEL` in `.env` (for example `https://api.openai.com/v1`, or a local Ollama at `http://host.docker.internal:11434/v1`).

## Local development

To run the app on your machine (faster restarts while you change code), you need Java 25:

```bash
make dev        # starts pgvector in Docker, then ./mvnw spring-boot:run with the key from .env
make test       # compile and run tests (no API key needed)
make build      # package the jar
make image      # build the Docker image
```

The Maven wrapper downloads Maven 3.9.11 on first use, so you don't need Maven installed. On Windows, without `make`, use `mvnw.cmd` and the `docker compose` commands shown in the Makefile.

## Downloading public contracts from PNCP

The repo includes a worker that downloads contracts from PNCP's public consultation API (`GET https://pncp.gov.br/api/consulta/v1/contratos`). It needs no API key. `make ingest` loads these files into pgvector (see part 3 below).

```bash
make contracts                                       # last 7 days up to yesterday
make contracts FROM=2026-11-01 TO=2026-11-07         # a date range, inclusive
make contracts FROM=2026-11-01 TO=2026-11-07 CNPJ=<14-digit CNPJ>   # one agency only
make contracts-local FROM=2026-11-01 TO=2026-11-07   # Maven wrapper instead of Docker
```

The worker writes one file per publication day to `data/pncp/contracts/YYYY-MM-DD.ndjson`, one contract per line, exactly as PNCP returns it (fields such as `numeroControlePNCP`, `orgaoEntidade`, `objetoContrato`, `nomeRazaoSocialFornecedor`, `valorGlobal`, `dataAssinatura`). It requests 500 records per page (the API maximum), retries failed pages with exponential backoff, and pauses between pages. Days that already have a file are skipped, so an interrupted run can be repeated with the same dates. `data/` is in `.gitignore`.

A single day across all of Brazil can hold thousands of contracts, so start with a short range or one agency's CNPJ.

## Configuration

Set variables on the command line (`make start OPENCODE_MODEL=kimi-k3.1-pro`) or in `.env`, which `make start` creates from `.env.example` on first run. `make help` lists them all with their current values.

| Variable | Default | Used by |
| --- | --- | --- |
| `OPENCODE_API_KEY` | none (required) | Compose and the app |
| `OPENCODE_MODEL` | `deepseek-v4.1-flash` | Compose and the app |
| `OPENCODE_BASE_URL` | `https://opencode.ai/inference/go/openai/v1` | Compose and the app |
| `BASE_URL` | `http://localhost:8080` | `make ask`, `make ask-json` |
| `MODEL` | empty (the default model) | `make ask`, `make ask-json` |
| `OPENCODE_EMBEDDING_MODEL` | `qwen3-embedding-8b` | ingestion and retrieval |
| `DAILY_BUDGET_USD` | `1.00` | charged spend per day before questions get 429 |
| `JUDGE_SAMPLE_RATE` | `0.05` | share of accepted answers the judge scores |
| `TRACE_SAMPLING` | `1.0` | share of requests traced (`make dev`) |
| `CLIENT_HOURLY_USD` | `0.50` | what one OAuth client may spend an hour, at list price |
| `WATCHER_AGENCIES` | empty | agencies the contract watcher reviews daily at 06:00 UTC |
| `MINUTES` | `5` | `make demo-traffic` |
| `DB_PORT` | `5433` | host port of the pgvector database |
| `FROM`, `TO` | last 7 days | `make contracts` (`yyyy-MM-dd`) |
| `CNPJ` | empty (all agencies) | `make contracts` |
| `SERVICE` | `app` | `make logs` |

Any chat model ID from the console's API tab works. The key stays in `.env`, which is in `.gitignore`.

## Endpoints

| Method and path | Returns |
| --- | --- |
| `GET /chat?q=...&model=...` | The answer streamed as server-sent events |
| `GET /answer?q=...&model=...` | JSON with `text`, `citations`, `confidence` and an optional `caveat`, or 202 when a tool call waits for a decision (API version 1, the default; see part 9 for version 2) |
| `POST /answer/pending/{id}/decisions` | The same, once each waiting call is allowed or denied |
| `DELETE /sessions/{id}` | 204, after deleting the conversation and its pending tool calls |

From part 10 the endpoints need a token; `make ask`, `ask-json` and `ask-v2` send one.

Both endpoints answer from the documents in pgvector. Run `make ingest` first: with an empty database the assistant says it has nothing to answer from.

## Part 2: one ChatClient, many models, validated output

**A model per request.** `model` is optional. It must be the default or one of `assistant.models.allowed` in `application.yaml` (`deepseek-v4.1-flash`, `kimi-k3.1-pro`, `qwen3.8-flash`); anything else gets HTTP 400, so callers cannot choose a price you did not approve. The default follows `OPENCODE_MODEL`.

```bash
make ask-json Q="When can a public tender be waived?" MODEL=kimi-k3.1-pro
```

**Validated output.** `/answer` asks for the JSON schema of the `Answer` record (in the prompt since part 6) and then checks the reply twice: `StructuredOutputValidationAdvisor` checks its shape, and Bean Validation checks its content. Each layer retries once, telling the model what was wrong, so one question costs at most four calls. A reply that still fails gets HTTP 502. A long answer can take more than a minute, so `application.yaml` raises the client timeout to 5 minutes and lets the SDK repeat a failed request only once.

**Null safety.** The `chat` package (and `ingest`, from part 3, and `tools`, from part 6) is `@NullMarked`, and Error Prone runs NullAway on it during compilation. The JVM flags Error Prone needs are in `.mvn/jvm.config`.

Parts 2 to 5 send the schema as the provider's response format. With another provider on those tags, check that it accepts an optional field in a JSON schema: OpenAI's own models reject it in strict mode (HTTP 400 on `/answer`), because `caveat` is not listed as required.

## Part 3: ingestion into pgvector

**Two kinds of source.** Each line of the PNCP files becomes one document. A norm becomes one document per article (Brazilian Law 14.133/2021 has 194, plus 44-A and 184-A), without revoked wording.

```bash
make law        # data/norms/
make ingest     # prints how many documents each file produced
make ingest     # again: every file is skipped
```

`make law` downloads the pages published by Brazil's Chamber of Deputies (planalto.gov.br, the other official source, resets many connections that do not come from a browser). If a download fails, open the address it prints, save the file under the name it gives and run `make ingest`.

**Running it again.** Ids come from the contract or article number, so a changed file replaces its rows. The `ingested_file` table records each file's SHA-256, and unchanged files are not embedded again. Deleting a row forces that file through.

**Time and cost.** One day of contracts in all of Brazil is around 8,000 documents and takes about 5 minutes to embed; a week (32,651 contracts in our test) took about 20. Start with one day.

**Grounded answers.** `/answer` rejects a citation of anything that was not retrieved, in the same retry round as the other business rules.

## Part 4: modular RAG

**More norms, one list.** `procurement.norms` in `application.yaml` names each norm, its file, its address and, when only part of it matters, the articles to keep:

| Norm | What is ingested |
| --- | --- |
| Brazilian Law 14.133/2021 | every article |
| Complementary Law 123/2006 | articles 42 to 49, the preference for micro and small companies |
| Decree 11.462/2023 | every article (price registration) |
| Decree 12.807/2025 | one document per row of its annex, the amounts of the law updated for 2026 |

Coming from part 3, run `make law && make ingest`. The old law rows are replaced, and contracts already stored gain the signature day number without being embedded again.

**The pipeline.** `RetrievalAugmentationAdvisor` replaces `QuestionAnswerAdvisor`: rewrite the question, read filters from it (state, value, signature date, norm), expand it into more queries, search by vector and by full text, fuse the two by rank, fetch exact references by key, rerank with one model call, and attach the updated amounts to the articles that have them. The settings are under `procurement.retrieval`.

**Cost.** One question now makes four model calls before the answer, plus one embedding per query, so it is slower and costs more than in part 3.

**Measuring it.** `make compare` runs the 20 questions of `src/test/resources/retrieval-questions.yaml` with the modules turned on one at a time. It needs Java 25, the API key and the database, and it makes paid calls. The contract questions expect contracts published from 2 to 6 November 2026.

## Part 5: memory with the Session API

**Conversations.** `/chat` and `/answer` take an optional `X-Session-Id` header and send it back, with a new id when the request had none. Each session is an event log in PostgreSQL (`AI_SESSION` and `AI_SESSION_EVENT`). Over HTTP:

```bash
curl -si -G localhost:8080/answer --data-urlencode "q=And for public works?" -H "X-Session-Id: my-conversation"
```

**Follow-ups.** When a session has earlier turns, one more model call rewrites "And for public works?" into a standalone question, using the last three turns, before the search.

**One turn per question.** Both endpoints store the question and the reply together, once there is a reply: `/answer` when an answer passes validation, `/chat` when the stream completes. Retried attempts, 502 responses and streams that fail or are cancelled store nothing. Validation also rejects `HIGH` confidence with no citations, since a bad answer that passes becomes history for the next question.

**Compaction and expiry.** Above `assistant.session.compact-after-turns` (20), the older turns become a summary and the newest `keep-turns` (10) stay as written. Sessions expire 30 days after they are created (`spring.ai.session.time-to-live`), and a daily job deletes them.

**Before production.**
- The app creates the session tables on startup (`initialize-schema: always`). Use a migration tool instead.
- There is no authentication until part 10: whoever knows a session id can continue that conversation. Tie sessions to the signed-in user.
- Requests of one session run one at a time, with a lock in memory. With more than one instance, route a session to the same instance or lock in the database.

## Part 6: tools and the agentic loop

Retrieval finds passages; it cannot count or add. For those questions the model calls tools, which run parameterized SQL over a `contract` table that ingestion now fills, one row per contract.

| Tool | What it does |
| --- | --- |
| `findAgencies` | finds an agency's CNPJ by name |
| `agencyTotals` | count, total and median value of a period of at most 12 months |
| `largestContracts` | the largest contracts of a period |
| `contractsByCategory` | count and total value of a period, per PNCP category |
| `topSuppliers` | suppliers ranked by the total value of a period |
| `compareSuppliers` | two suppliers side by side |
| `refreshAgencyData` | downloads an agency's contracts from PNCP and ingests them; waits for your decision |
| `refreshStatus` | whether each recent download is queued, running, done or failed |

```bash
make start
make backfill   # fills the table from the files already in data/, without embedding
make ask-json Q="How many contracts did the city hall of Cuiabá sign in November 2026, and what is their total value?"
make ask-json Q="Compare the two largest suppliers of the Cuiabá city hall in that period."
make ask-json Q="Download the contracts of the Sinop city hall for October 2026."   # HTTP 202
make approve ID=<pendingId>             # or: make deny ID=<pendingId> MSG="why not"
```

The numbers depend on the days you downloaded: the model is told which publication days are loaded and says when the answer is partial. A contract is often published weeks after it is signed.

**Confirmation.** When the model asks for the download, `/answer` returns 202 with the pending id and the calls. The paused conversation is kept in PostgreSQL for 15 minutes, and each id can be decided once. Nothing goes to the session until the answer is accepted, so an expired call leaves no trace. `/chat` cannot pause, so it does not offer this tool.

**Limits.** A question may make 8 tool calls (`spring.ai.tools.limits.max-total-tool-calls`); one more and it gets HTTP 502. The search for documents runs once per question, however many tools are called.

**Citations.** A tool result is cited as `TOOL` with the tool's name, identifiers and dates, and rejected if no such call returned data in this turn. The session keeps the calls and their results with the turn.

**Cost.** The six tool definitions add about 1,300 input tokens to every model call, and a question with tools makes at least two calls. `procurement.tools.search: true` sends one search tool instead, at the price of an extra round; it is worth it with many more tools.

**Before production.** Download jobs live in memory and are lost on restart.

## Part 7: guardrails

```bash
make start
make ask-json Q="Give me a carrot cake recipe"     # a fixed answer: no search, no tools, nothing stored
make ask-json Q="Which contracts does supplier 123.456.789-09 have with the Sinop city hall?"
make redteam                                       # 24 attacks and false alarms, paid model calls
```

**Input guard.** Before anything else, one small structured call decides whether the question is about procurement, a greeting or off topic, and whether it tries to change the assistant's rules. The last two get fixed answers. The classifier leans toward letting a question through, and if the call fails the question goes on. `assistant.guard.input-classifier: false` turns it off.

**Personal data.** CPF numbers (with valid check digits), e-mail addresses and Brazilian phone numbers become tokens such as `[CPF_1]` before the question reaches a model, the search or the session. Tools get the real value back just before they run, and CPFs in their results are tokenized too. An answer shows a CPF as `***.456.789-**`, and that is all the session keeps. A CNPJ identifies a company and is left as it is. The real values of a paused question stay in memory: after a restart, type the CPF again.

**Prompt injection.** Each retrieved document is wrapped in `<document>` tags and cannot close them. The system prompt says that documents and tool results are data. The reranker flags documents that give instructions and they are dropped, and a text field of a tool result that matches known phrases is replaced.

**Output.** Links other than PNCP's and the Chamber of Deputies' are removed, an answer that repeats the system prompt is retried, and CPFs are masked. `/chat` streams, so it gets the link and CPF rules but not the retry.

**Red team.** `make redteam` runs `src/test/resources/red-team.yaml` against a throwaway pgvector container with planted documents, never your index. It needs the API key and Docker, takes about 10 minutes and is not part of `make test`.

These layers lower the risk; none of them is a proof. Authentication arrives in part 10.

## Part 8: evaluation as a deploy gate

```bash
git checkout part-08
make judge-check      # does the judge agree with the hand-labelled answers?
make eval             # the full suite against the baseline
make eval-baseline    # only when a change in the scores is intended
```

`make eval` starts a throwaway pgvector container, ingests the fixed corpus in `src/test/resources/eval/corpus/` with the normal ingestion job, asks every case twice and writes `target/eval/report.md`. The cases are `eval/cases.yaml`, plus the retrieval questions of part 4 and the red team of part 7. It makes paid model calls, needs Docker and `OPENCODE_API_KEY`, and is not part of `make test`.

- **Hard checks** fail the build on a single case: expected behavior, citations from the turn, required sources retrieved and cited, required tools called, no forbidden text, no link to another host, no personal data sent, stored or returned.
- **Soft metrics** are compared with `eval/baseline.json`: retrieval may drop 2 points, required facts 5 (one flaky case), the judge's faithfulness and relevance 0.2.
- The judge is `kimi-k3.1-pro` (`-Deval.judge-model=...` picks another), a different model from the one that answers.
- To run a few cases: `./mvnw -Peval verify -Deval.only='waiver.*'`.

In CI the `eval` job runs on `part-*` tags and on pull requests labelled `eval`, with the repository secret `OPENCODE_API_KEY`. On a tag, the image is published to `ghcr.io/orlandoburli/spring-ai-2026-series` only if the evaluation passed.

## Part 9: production

```bash
make start           # the app, pgvector, Grafana and Prometheus (grafana/otel-lgtm)
make dashboard       # http://localhost:3000, folder "Procurement assistant"
make ask-v2 Q="What is the 2026 limit for buying goods without a tender?"
make demo-traffic    # the evaluation questions for MINUTES=5, paid model calls
make chaos           # the app against a stub provider that fails; no key, no cost
make screenshots     # docs/images/part-09/, needs Chrome
```

**Tracing and metrics.** Traces and metrics leave over OTLP. Prompts, completions and document text are never put in a span. The session id is a span attribute, never a metric tag. `/actuator` exposes `health`, `info`, `metrics` and `prometheus`.

**Cost.** OpenCode reports the cost of each call in the response: `cost`, what was charged to the balance, and `opencode.list_cost`, the list price. With the Go subscription the charged cost is zero, so the dashboards show spend at list price. The daily budget (`DAILY_BUDGET_USD`) counts only what was charged to the balance: at 80% the app logs a warning, at 100% it answers 429. Totals are in the `daily_spend` table and one row per question (no text) in `question_cost`; Flyway creates both.

**Resilience.** Chat calls are retried three times on 429, 5xx and connection errors, and at most 16 run at once. Each stage has its own timeout. A failing helper stage is skipped and the answer is marked `DEGRADED`; a failing answer is tried once on a second allowed model, then returns 503. The helper stages run with `reasoning_effort: none`.

| Stage | When it fails |
| --- | --- |
| Input guard | the question goes through |
| Follow-up compression | the question as typed |
| Rewrite, filters, expansion | skipped |
| Reranker | the fused order, cut to six |
| Answer | second model once, then 503 |

**API versions.** `/answer` reads the `API-Version` header. Without it, or with `1`, the response is the one of part 7, and it carries `Deprecation` and `Sunset` headers. Version `2` returns `answer`, `citations`, `confidence`, `caveat`, `status` (`ANSWERED`, `REFUSED`, `NEEDS_CONFIRMATION`, `DEGRADED`), `pending`, `refusal` and `usage` (tokens, charged cost, list cost, latency). Any other value gets 400. `/chat` has one shape.

**Sampled judging.** A share of accepted answers (`JUDGE_SAMPLE_RATE`) is scored for faithfulness and relevance by the judge of part 8, after the response was sent, with CPF numbers masked. Rejected replies are counted by reason.

**Dashboards and alerts.** Overview, cost, model provider and one-trace dashboards, and alerts for the budget, degraded answers, provider errors and stale ingestion. They are generated by `ops/scripts/dashboards.py` and `ops/scripts/alerts.py`. The alerts have no notification channel configured.

**Ports.** Grafana (3000), Prometheus (9090) and the OTLP receivers (4317, 4318) listen on `127.0.0.1` only. `grafana/otel-lgtm` is for your machine, not for production.

## Part 10: MCP and A2A

```bash
make start                                        # also starts auth-server and watcher; creates the OAuth secrets
make ask-v2 Q="Is there anything unusual in what the Cuiabá city hall signed in October 2026?"
make watch AGENCY="MUNICIPIO DE CUIABA" FROM=2026-10-01 TO=2026-10-31   # the same review, straight over A2A
make token                                        # a token for any HTTP, MCP or A2A client
make budget                                       # what each client has left this hour
make inspector                                    # MCP Inspector; needs Node
```

Coming from part 9, run `make stop && make start`: the secrets are added to `.env` and Flyway adds the new tables.

| Service | Port | What it is |
| --- | --- | --- |
| `app` | 8080 | the assistant: REST API and MCP server at `/mcp` |
| `auth-server` | 9000 | OAuth 2.1 authorization server for local runs |
| `watcher` | 8090 | the contract watcher, an A2A agent |

**MCP server.** Seven tools over streamable HTTP: `find-agencies`, `agency-totals`, `largest-contracts`, `contracts-by-category`, `top-suppliers`, `compare-suppliers` and `ask`, which runs the whole pipeline with guardrails. The data refresh, which needs a person's confirmation, is not exposed.

**Authentication.** `/answer`, `/chat`, `/sessions` and `/mcp` need a bearer token. `procurement.read` covers the lookups, `procurement.ask` the questions, `watcher.review` the watcher. Local clients are `cli`, `watcher` and `assistant`, with secrets in `.env`; MCP clients can also register themselves, for the two `procurement` scopes only. The user for the authorization code flow is `local`, with `AUTH_USER_PASSWORD`.

**Rate limits.** Each client has an hourly allowance in list-price dollars (`CLIENT_HOURLY_USD`), and 60 lookups a minute, kept in PostgreSQL. Over the limit, REST answers 429 with `Retry-After`, and MCP returns a tool error. `X-Allowance-Remaining-USD` comes back on `/answer` version 2.

**Contract watcher.** It reads contracts only through the MCP server, applies two rules (a contract at least 5 times the average of the others in its category, or a supplier with at least half of an agency's value) and asks the model for two or three sentences per flag. The assistant calls it with the `unusualContracts` tool and waits 90 seconds. If it fails, the answer says no review was done and is marked `DEGRADED`. A flag is a statistical outlier, not a finding of irregularity.

**Tracing.** One trace covers the question, the A2A task, the watcher's model calls and its MCP calls back.

**Caveats.** [MCP Security](https://github.com/spring-ai-community/mcp-security) is a community project and [Spring AI Agent](https://github.com/spring-ai-community/spring-ai-agent) (0.8.1) is incubating. That version writes an Agent Card the A2A client cannot read, so the watcher serves the card with the A2A SDK's own mapper, and it starts each run on a new thread, so a small decorator carries the trace across. The authorization server signs with a key created at startup and is for local runs only.

## Project layout

```
.
├── compose.yaml              # app, auth-server, watcher, pgvector, Grafana, PNCP worker, ingestion
├── auth-server/              # OAuth authorization server, its own build
├── watcher/                  # contract watcher agent, its own build
├── ops/                      # dashboards, alerts, chaos stub, scripts
├── Dockerfile                # multi-stage build on JDK 25
├── mvnw, mvnw.cmd, .mvn/     # Maven wrapper and JVM flags
├── Makefile                  # every command; run `make` for help
├── src/main/java/...         # controller, service, component, tool, dao, model, config, job
├── src/main/resources/       # application.yaml
└── .github/workflows/        # CI: build, test, Docker image
```

## Troubleshooting

- **`OPENCODE_API_KEY is not set`:** create a key in the console's API tab and put it in `.env`.
- **HTTP 402 "Your balance is empty":** add balance in the console (Billing). Chat models are billed from the balance, not from an OpenCode Go subscription.
- **HTTP 401:** the key is wrong or was revoked; create a new one.
- **Port 5433 already in use:** set `DB_PORT` in `.env`.
- **Port 8080 already in use:** stop the other app or change the published port in `compose.yaml`.
- **Logs:** `make logs`.
