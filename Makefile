# Spring AI in 2026: companion code
# Run `make` or `make help` to see every target, its variables and examples.
#
# Compatible with GNU Make 3.81 (the version macOS ships) and newer.

SHELL := /bin/bash
.DEFAULT_GOAL := help

# Settings from .env (copy .env.example), overridable on the command line.
-include .env

##@ Variables
OPENCODE_MODEL ?= deepseek-v4.1-flash  ## Chat model ID from the OpenCode console (API tab)
BASE_URL     ?= http://localhost:8080   ## Where `make ask` sends questions
Q            ?=                         ## Question for `make ask` / `make ask-json`
MODEL        ?=                         ## Model for one question, from the allowed list (empty: the default)
ID           ?=                         ## Pending id of a paused question, for `make approve` and `make deny`
MSG          ?=                         ## Why a call is denied; the model reads it
MINUTES      ?= 5                        ## How long `make demo-traffic` asks questions
FROM         ?=                         ## First publication date for `make contracts` (yyyy-MM-dd; default: 7 days before TO)
TO           ?=                         ## Last publication date for `make contracts` (yyyy-MM-dd; default: yesterday)
CNPJ         ?=                         ## Only contracts of this agency (14-digit CNPJ) for `make contracts`
DB_PORT      ?= 5433                    ## Host port of the pgvector database
SERVICE      ?= app                     ## Compose service for `make logs`
COMPOSE      ?= docker compose          ## Compose command

# Make keeps the spaces before a trailing comment in a value; strip them.
override OPENCODE_MODEL := $(strip $(OPENCODE_MODEL))
override BASE_URL     := $(strip $(BASE_URL))
override Q            := $(strip $(Q))
override MODEL        := $(strip $(MODEL))
override ID           := $(strip $(ID))
override FROM         := $(strip $(FROM))
override MINUTES      := $(strip $(MINUTES))
override TO           := $(strip $(TO))
override CNPJ         := $(strip $(CNPJ))
override DB_PORT      := $(strip $(DB_PORT))
override SERVICE      := $(strip $(SERVICE))
override COMPOSE      := $(strip $(COMPOSE))

export OPENCODE_MODEL
export DB_PORT
# Optional; .env may set it.
export OPENCODE_EMBEDDING_MODEL
ifeq ($(strip $(OPENCODE_EMBEDDING_MODEL)),)
unexport OPENCODE_EMBEDDING_MODEL
endif
# OPENCODE_API_KEY (and optionally OPENCODE_BASE_URL) come from .env or the environment.
export OPENCODE_API_KEY
export OPENCODE_BASE_URL
# An exported empty variable would override the application.yaml default (an empty
# base URL sends requests to api.openai.com), so only export the ones that have a value.
ifeq ($(strip $(OPENCODE_API_KEY)),)
unexport OPENCODE_API_KEY
endif
ifeq ($(strip $(OPENCODE_BASE_URL)),)
unexport OPENCODE_BASE_URL
endif
export HOST_UID := $(shell id -u)
export HOST_GID := $(shell id -g)

MVNW := ./mvnw

# Colors only when writing to a terminal and NO_COLOR is unset.
ifeq ($(shell test -t 1 && test -z "$$NO_COLOR" && echo yes),yes)
  BOLD  := \033[1m
  CYAN  := \033[36m
  DIM   := \033[2m
  RESET := \033[0m
endif

##@ Help
.PHONY: help
help: ## Show this help
	@printf "$(BOLD)Spring AI in 2026: procurement assistant$(RESET)\n"
	@printf "Usage: make $(CYAN)<target>$(RESET) [VARIABLE=value ...]\n"
	@printf "$(DIM)Model: $(OPENCODE_MODEL) at $(or $(OPENCODE_BASE_URL),OpenCode), API key $(if $(OPENCODE_API_KEY),set,not set)$(RESET)\n"
	@awk 'BEGIN { FS = ":.*## " } \
	  /^##@ / && $$0 !~ /Variables/ { printf "\n$(BOLD)%s$(RESET)\n", substr($$0, 5); next } \
	  /^[a-zA-Z0-9_-]+:.*## / { printf "  $(CYAN)%-16s$(RESET) %s\n", $$1, $$2 }' $(MAKEFILE_LIST)
	@printf "\n$(BOLD)Variables$(RESET) $(DIM)(set in .env or on the command line)$(RESET)\n"
	@awk '/^[A-Z_]+ +\?=.*## / { \
	    split($$0, parts, "## "); split(parts[1], lhs, "\\?="); \
	    name = lhs[1]; gsub(/ /, "", name); value = lhs[2]; gsub(/^ +| +$$/, "", value); \
	    if (value == "") value = "empty"; \
	    printf "  $(CYAN)%-15s$(RESET) %s $(DIM)[%s]$(RESET)\n", name, parts[2], value }' $(MAKEFILE_LIST)
	@printf "\n$(BOLD)Examples$(RESET)\n"
	@printf "  make start\n"
	@printf "  make ask Q=\"What are the types of public tender?\"\n"
	@printf "  make contracts FROM=2026-11-01 TO=2026-11-07\n"
	@printf "  make law && make ingest\n"
	@printf "  make start OPENCODE_MODEL=kimi-k3.1-pro\n"
	@printf "  make ask-json Q=\"Explain art. 75 of Law 14.133\" MODEL=kimi-k3.1-pro\n"
	@printf "\nRun $(CYAN)make doctor$(RESET) to check prerequisites.\n"

##@ Run the stack
.PHONY: start stop restart status logs clean
start: env key secrets ## Check the OpenCode key, build and start the app, wait until ready
	@echo "Building and starting the app (first run takes a few minutes)..."
	@$(COMPOSE) up --build -d auth-server app watcher lgtm
	@printf "Waiting for $(BASE_URL) "
	@for i in $$(seq 1 120); do \
	  code=$$(curl -s -o /dev/null -w '%{http_code}' $(BASE_URL)/ || true); \
	  if [ "$$code" != "000" ]; then printf "\nReady. Try: make ask Q=\"What are the types of public tender?\"\nGrafana: http://localhost:3000   Prometheus: http://localhost:9090\n"; exit 0; fi; \
	  printf "."; sleep 5; \
	done; \
	printf "\nThe app did not start in time. See: make logs\n" >&2; exit 1

stop: ## Stop the stack
	@$(COMPOSE) --profile worker --profile ingest down --remove-orphans

restart: stop start ## Stop, rebuild and start again

status: ## Show the state of each container
	@$(COMPOSE) ps

logs: ## Follow logs of one service (SERVICE=app)
	@$(COMPOSE) logs -f $(SERVICE)

clean: ## Stop the stack, delete the vector database and the Maven build output
	@$(COMPOSE) --profile worker --profile ingest down --volumes
	@rm -rf target
	@echo "Removed containers, the vector database and target/. Downloads in data/ were kept."

##@ Ask the assistant
# A fresh token of the "cli" client for each call.
AUTH = -H "Authorization: Bearer $$(ops/scripts/token.sh)"

# The conversation id is kept in .session, so each question follows the last one.
SESSION_HEADER = -H "X-Session-Id: $$(cat .session 2>/dev/null)" -D .session.headers
SAVE_SESSION   = id=$$(sed -n 's/^[Xx]-[Ss]ession-[Ii]d: *//p' .session.headers 2>/dev/null | tr -d '\r'); \
                 if [ -n "$$id" ]; then echo "$$id" > .session; fi; rm -f .session.headers

.PHONY: token
token: ## Print an access token for the "cli" client
	@ops/scripts/token.sh

.PHONY: ask ask-json ask-v2 new-session approve deny send-decision
ask: ## Stream an answer: make ask Q="your question"
	@test -n "$(Q)" || { echo 'Usage: make ask Q="your question"' >&2; exit 2; }
	@curl -sN -G "$(BASE_URL)/chat" $(AUTH) $(SESSION_HEADER) --data-urlencode "q=$(Q)" $(if $(MODEL),--data-urlencode "model=$(MODEL)") | awk '/^\{/ { print } /^data:/ { sub(/^data: ?/, ""); if (n++) printf "\n"; printf "%s", $$0; fflush(); next } { n = 0 }'; echo; \
	$(SAVE_SESSION)

ask-json: ## Get a structured JSON answer: make ask-json Q="your question"
	@test -n "$(Q)" || { echo 'Usage: make ask-json Q="your question"' >&2; exit 2; }
	@curl -s -G "$(BASE_URL)/answer" $(AUTH) $(SESSION_HEADER) --data-urlencode "q=$(Q)" $(if $(MODEL),--data-urlencode "model=$(MODEL)") -o .answer.json -w '%{stderr}HTTP %{http_code}\n'; \
	cat .answer.json; echo; \
	$(SAVE_SESSION)

ask-v2: ## The same in API version 2, with status, refusal and usage: make ask-v2 Q="..."
	@test -n "$(Q)" || { echo 'Usage: make ask-v2 Q="your question"' >&2; exit 2; }
	@curl -s -G "$(BASE_URL)/answer" -H 'API-Version: 2' $(AUTH) $(SESSION_HEADER) --data-urlencode "q=$(Q)" $(if $(MODEL),--data-urlencode "model=$(MODEL)") -o .answer.json -w '%{stderr}HTTP %{http_code}\n'; \
	cat .answer.json; echo; \
	$(SAVE_SESSION)

approve: ## Run what the last ask-json paused on: make approve ID=...
	@$(MAKE) --no-print-directory send-decision ID="$(ID)" ALLOW=true

deny: ## Refuse what the last ask-json paused on: make deny ID=... [MSG="why"]
	@$(MAKE) --no-print-directory send-decision ID="$(ID)" ALLOW=false

send-decision:
	@test -n "$(ID)" || { echo 'Usage: make approve ID=<pendingId>, or make deny ID=<pendingId> [MSG="why"]' >&2; exit 2; }
	@why=""; if [ -n "$(MSG)" ]; then why=",\"message\":\"$(MSG)\""; fi; \
	decisions=""; \
	for key in $$(grep -o '"key":"[^"]*"' .answer.json 2>/dev/null | cut -d'"' -f4); do \
	  decisions="$$decisions$${decisions:+,}{\"key\":\"$$key\",\"allow\":$(ALLOW)$$why}"; \
	done; \
	test -n "$$decisions" || { echo 'The last ask-json did not pause on a tool call.' >&2; exit 2; }; \
	curl -s -X POST "$(BASE_URL)/answer/pending/$(ID)/decisions" $(AUTH) -H 'Content-Type: application/json' \
	  -d "{\"decisions\":[$$decisions]}" -D .session.headers -o .answer.json -w '%{stderr}HTTP %{http_code}\n'; \
	cat .answer.json; echo; \
	$(SAVE_SESSION)

new-session: ## Start a new conversation
	@rm -f .session
	@echo "The next question starts a new conversation."

##@ Production (part 9)
.PHONY: dashboard demo-traffic chaos screenshots budget watch inspector
watch: ## Ask the contract watcher for a review over A2A: make watch AGENCY="..." [FROM=... TO=...]
	@test -n "$(AGENCY)" || { echo 'Usage: make watch AGENCY="name or CNPJ" [FROM=2026-11-01 TO=2026-11-30]' >&2; exit 2; }
	@ops/scripts/watch.sh "$(AGENCY)" "$(FROM)" "$(TO)"

inspector: ## Open the MCP Inspector (needs Node); connect to http://localhost:8080/mcp
	@npx -y @modelcontextprotocol/inspector@latest
budget: ## Show what each client has left of its hourly allowance
	@$(COMPOSE) exec -T app bash -c 'exec 3<>/dev/tcp/127.0.0.1/8080; \
	  printf "GET /actuator/allowances HTTP/1.0\r\nHost: localhost\r\n\r\n" >&3; sed "1,/^\r$$/d" <&3'; echo
dashboard: ## Open Grafana (dashboards in the Procurement assistant folder)
	@echo "http://localhost:3000"; open http://localhost:3000 2>/dev/null || xdg-open http://localhost:3000 2>/dev/null || true

demo-traffic: ## Ask the evaluation questions for MINUTES minutes (paid model calls)
	@ops/scripts/demo-traffic.sh "$(MINUTES)" "$(BASE_URL)"

chaos: ## Restart the app against a stub provider that fails on purpose; no key, no cost
	@$(COMPOSE) -f compose.yaml -f ops/chaos/compose.chaos.yaml up --build -d auth-server app watcher lgtm chaos-stub
	@echo "The app now talks to the stub. Send traffic with make demo-traffic; undo with make start."

screenshots: ## Save the dashboards and a trace to docs/images/part-10 (needs Chrome)
	@ops/scripts/screenshots.sh

##@ PNCP data
.PHONY: contracts contracts-local
contracts: ## Download PNCP contracts in Docker (FROM, TO, CNPJ optional) into data/pncp/contracts
	@mkdir -p data/pncp
	@PNCP_FROM="$(FROM)" PNCP_TO="$(TO)" PNCP_AGENCY_CNPJ="$(CNPJ)" \
	  $(COMPOSE) --profile worker run --rm --build worker
	@echo "Latest files in data/pncp/contracts:"; ls -1 data/pncp/contracts | tail -n 10

contracts-local: ## Same as contracts, but runs with the Maven wrapper (requires Java 25)
	@mkdir -p data/pncp
	@PNCP_FROM="$(FROM)" PNCP_TO="$(TO)" PNCP_AGENCY_CNPJ="$(CNPJ)" PNCP_OUTPUT_DIR=./data/pncp \
	  $(MVNW) -q spring-boot:run -Dspring-boot.run.profiles=worker

##@ Ingestion
.PHONY: law ingest ingest-local db
law: ## Download every norm listed in application.yaml into data/norms
	@mkdir -p data/norms
	@awk '$$1 == "file:" { file = $$2 } $$1 == "url:" && file != "" { print file, $$2; file = "" }' \
	  src/main/resources/application.yaml | { failed=0; while read -r file url; do \
	    if curl -fsSL --max-time 90 -A procurement-assistant -o "data/$$file.tmp" "$$url"; then \
	      mv "data/$$file.tmp" "data/$$file"; printf "Saved data/%s\n" "$$file"; \
	    else \
	      rm -f "data/$$file.tmp"; failed=1; \
	      printf "The download failed.\nOpen %s\nin your browser and save it as data/%s.\n" "$$url" "$$file" >&2; \
	    fi; \
	  done; exit $$failed; }

db: ## Start only the database (for make dev and make ingest-local)
	@$(COMPOSE) up -d --wait postgres

ingest: key ## Embed new or changed files in data/ into pgvector, in Docker
	@mkdir -p data
	@$(COMPOSE) --profile ingest run --rm --build ingest

ingest-local: key db ## Same as ingest, but runs with the Maven wrapper (requires Java 25)
	@DB_URL=jdbc:postgresql://localhost:$(DB_PORT)/procurement $(MVNW) -q spring-boot:run -Dspring-boot.run.profiles=ingest

.PHONY: backfill
backfill: ## Fill the contract table from the files in data/, without embedding anything
	@INGEST_BACKFILL=true OPENCODE_API_KEY=$${OPENCODE_API_KEY:-unused} \
	  $(COMPOSE) --profile ingest run --rm --build ingest

.PHONY: compare
compare: key db ## Compare retrieval with each RAG module turned on, over 20 questions (paid model calls)
	@DB_URL=jdbc:postgresql://localhost:$(DB_PORT)/procurement $(MVNW) -q test \
	  -Dtest=RetrievalComparison -Dcompare=true

.PHONY: redteam
redteam: key ## Attack the guardrails with red-team.yaml, over a throwaway database (paid model calls)
	@$(MVNW) -q test -Dtest=RedTeamRun -Dredteam=true

.PHONY: eval eval-baseline judge-check
eval: key ## Evaluate the answers and compare with eval/baseline.json (paid model calls, needs Docker)
	@$(MVNW) -B -q -Peval verify

eval-baseline: key ## Run the evaluation and make its scores the new baseline (paid model calls)
	@$(MVNW) -B -q -Peval verify -Deval.baseline=true

judge-check: key ## How often the judge agrees with eval/judge-labels.yaml (paid model calls)
	@$(MVNW) -B -q test -Dtest=JudgeCheck -Djudge.check=true

##@ Development (Java 25 on your machine)
.PHONY: secrets key dev build test image doctor
secrets: env ## Generate the OAuth secrets that .env does not have yet
	@ops/scripts/secrets.sh

key: env ## Check that OPENCODE_API_KEY is set (in .env or the environment)
	@test -n "$(OPENCODE_API_KEY)" || { \
	  printf "OPENCODE_API_KEY is not set.\n" >&2; \
	  printf "  1. Open https://opencode.ai/console, go to the API tab and click Create API key.\n" >&2; \
	  printf "  2. Add a few dollars of balance (Billing); part 1 costs a fraction of a cent per question.\n" >&2; \
	  printf "  3. Put the key in .env: OPENCODE_API_KEY=oc_sk_...\n" >&2; \
	  exit 1; }

dev: key db ## Run the app on your machine with the Maven wrapper (fast restarts)
	@DB_URL=jdbc:postgresql://localhost:$(DB_PORT)/procurement $(MVNW) spring-boot:run

build: ## Compile and package the app (skips tests)
	@$(MVNW) -B -q package -DskipTests
	@ls -1 target/*.jar

test: ## Compile and run the tests (no API key or network to the model needed)
	@$(MVNW) -B verify
	@MAVEN_PROJECT=auth-server/pom.xml $(MVNW) -B verify
	@MAVEN_PROJECT=watcher/pom.xml $(MVNW) -B verify

image: ## Build the Docker image only
	@docker build -t procurement-assistant .

doctor: ## Check Docker, Compose, curl, the OpenCode key and, for dev, Java 25
	@ok=1; \
	check() { if command -v $$1 >/dev/null 2>&1; then printf "  $(CYAN)ok$(RESET)      %s\n" "$$1"; else printf "  missing $$1 %s\n" "$$2"; ok=0; fi; }; \
	check docker "(required)"; \
	check curl "(required for make ask)"; \
	if [ -n "$(OPENCODE_API_KEY)" ]; then printf "  $(CYAN)ok$(RESET)      OPENCODE_API_KEY is set\n"; \
	else printf "  missing OPENCODE_API_KEY in .env (run make key for instructions)\n"; ok=0; fi; \
	if $(COMPOSE) version >/dev/null 2>&1; then printf "  $(CYAN)ok$(RESET)      %s\n" "$(COMPOSE)"; else printf "  missing $(COMPOSE) (required)\n"; ok=0; fi; \
	if command -v java >/dev/null 2>&1; then \
	  v=$$(java -version 2>&1 | grep -m1 'version' | sed -E 's/.*version "([0-9]+).*/\1/'); \
	  if [ "$$v" -ge 25 ] 2>/dev/null; then printf "  $(CYAN)ok$(RESET)      java %s\n" "$$v"; \
	  else printf "  java $$v found; Java 25 is needed only for dev, build, test and contracts-local\n"; fi; \
	else printf "  no java  (needed only for dev, build, test and contracts-local)\n"; fi; \
	[ $$ok = 1 ] && echo "Ready for make start." || { echo "Install the missing tools first." >&2; exit 1; }

.PHONY: env
# Create .env from the example on first use (not listed in help).
env:
	@test -f .env || { cp .env.example .env; echo "Created .env from .env.example"; }
