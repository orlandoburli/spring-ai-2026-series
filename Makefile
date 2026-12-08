# Spring AI in 2026: companion code
# Run `make` or `make help` to see every target, its variables and examples.
#
# Compatible with GNU Make 3.81 (the version macOS ships) and newer.

SHELL := /bin/bash
.DEFAULT_GOAL := help

# Settings from .env (copy .env.example), overridable on the command line.
-include .env

##@ Variables
OLLAMA_MODEL ?= qwen3:8b                ## Ollama chat model used by Compose and the app
BASE_URL     ?= http://localhost:8080   ## Where `make ask` sends questions
Q            ?=                         ## Question for `make ask` / `make ask-json`
FROM         ?=                         ## First publication date for `make contracts` (yyyy-MM-dd; default: 7 days before TO)
TO           ?=                         ## Last publication date for `make contracts` (yyyy-MM-dd; default: yesterday)
CNPJ         ?=                         ## Only contracts of this agency (14-digit CNPJ) for `make contracts`
SERVICE      ?= app                     ## Compose service for `make logs` (app, ollama, ollama-pull)
COMPOSE      ?= docker compose          ## Compose command

# Make keeps the spaces before a trailing comment in a value; strip them.
override OLLAMA_MODEL := $(strip $(OLLAMA_MODEL))
override BASE_URL     := $(strip $(BASE_URL))
override Q            := $(strip $(Q))
override FROM         := $(strip $(FROM))
override TO           := $(strip $(TO))
override CNPJ         := $(strip $(CNPJ))
override SERVICE      := $(strip $(SERVICE))
override COMPOSE      := $(strip $(COMPOSE))

export OLLAMA_MODEL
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
	@awk 'BEGIN { FS = ":.*## " } \
	  /^##@ / && $$0 !~ /Variables/ { printf "\n$(BOLD)%s$(RESET)\n", substr($$0, 5); next } \
	  /^[a-zA-Z0-9_-]+:.*## / { printf "  $(CYAN)%-16s$(RESET) %s\n", $$1, $$2 }' $(MAKEFILE_LIST)
	@printf "\n$(BOLD)Variables$(RESET) $(DIM)(set in .env or on the command line)$(RESET)\n"
	@awk '/^[A-Z_]+ +\?=.*## / { \
	    split($$0, parts, "## "); split(parts[1], lhs, "\\?="); \
	    name = lhs[1]; gsub(/ /, "", name); value = lhs[2]; gsub(/^ +| +$$/, "", value); \
	    if (value == "") value = "empty"; \
	    printf "  $(CYAN)%-13s$(RESET) %s $(DIM)[%s]$(RESET)\n", name, parts[2], value }' $(MAKEFILE_LIST)
	@printf "\n$(BOLD)Examples$(RESET)\n"
	@printf "  make start\n"
	@printf "  make ask Q=\"What is a pregão eletrônico?\"\n"
	@printf "  make contracts FROM=2026-11-01 TO=2026-11-07\n"
	@printf "  make dev OLLAMA_MODEL=qwen3:4b\n"
	@printf "\nRun $(CYAN)make doctor$(RESET) to check prerequisites.\n"

##@ Run the stack (Docker only)
.PHONY: start stop restart status logs clean
start: env ## Build and start Ollama, the model download and the app; wait until ready
	@echo "Starting Ollama, pulling $(OLLAMA_MODEL) and building the app (first run takes a few minutes)..."
	@$(COMPOSE) up --build -d
	@printf "Waiting for $(BASE_URL) "
	@for i in $$(seq 1 120); do \
	  code=$$(curl -s -o /dev/null -w '%{http_code}' $(BASE_URL)/ || true); \
	  if [ "$$code" != "000" ]; then printf "\nReady. Try: make ask Q=\"What is a pregão eletrônico?\"\n"; exit 0; fi; \
	  printf "."; sleep 5; \
	done; \
	printf "\nThe app did not start in time. See: make logs\n" >&2; exit 1

stop: ## Stop the stack (keeps the downloaded model)
	@$(COMPOSE) down

restart: stop start ## Stop, rebuild and start again

status: ## Show the state of each container
	@$(COMPOSE) ps

logs: ## Follow logs of one service (SERVICE=app|ollama|ollama-pull)
	@$(COMPOSE) logs -f $(SERVICE)

clean: ## Stop the stack, delete the downloaded model volume and the Maven build output
	@$(COMPOSE) down --volumes
	@rm -rf target
	@echo "Removed containers, the ollama volume and target/. Downloaded contracts in data/ were kept."

##@ Ask the assistant
.PHONY: ask ask-json
ask: ## Stream an answer: make ask Q="your question"
	@test -n "$(Q)" || { echo 'Usage: make ask Q="your question"' >&2; exit 2; }
	@curl -sN -G "$(BASE_URL)/chat" --data-urlencode "q=$(Q)" | awk '{ sub(/^data:/, ""); printf "%s", $$0; fflush() }'; echo

ask-json: ## Get a structured JSON answer: make ask-json Q="your question"
	@test -n "$(Q)" || { echo 'Usage: make ask-json Q="your question"' >&2; exit 2; }
	@curl -s -G "$(BASE_URL)/answer" --data-urlencode "q=$(Q)"; echo

##@ PNCP data
.PHONY: contracts contracts-local
contracts: ## Download PNCP contracts in Docker (FROM, TO, CNPJ optional) into data/pncp/contratos
	@mkdir -p data/pncp
	@PNCP_FROM="$(FROM)" PNCP_TO="$(TO)" PNCP_CNPJ_ORGAO="$(CNPJ)" \
	  $(COMPOSE) --profile worker run --rm --build worker
	@echo "Latest files in data/pncp/contratos:"; ls -1 data/pncp/contratos | tail -n 10

contracts-local: ## Same as contracts, but runs with the Maven wrapper (requires Java 25)
	@mkdir -p data/pncp
	@PNCP_FROM="$(FROM)" PNCP_TO="$(TO)" PNCP_CNPJ_ORGAO="$(CNPJ)" PNCP_OUTPUT_DIR=./data/pncp \
	  $(MVNW) -q spring-boot:run -Dspring-boot.run.profiles=worker

##@ Development (Java 25 on your machine)
.PHONY: ollama dev build test image doctor
ollama: env ## Start only Ollama in Docker and pull the model
	@$(COMPOSE) up -d ollama
	@$(COMPOSE) run --rm ollama-pull

dev: ollama ## Run the app on your machine against Ollama in Docker (fast restarts)
	@$(MVNW) spring-boot:run

build: ## Compile and package the app (skips tests)
	@$(MVNW) -B -q package -DskipTests
	@ls -1 target/*.jar

test: ## Compile and run the tests (no Ollama needed)
	@$(MVNW) -B verify

image: ## Build the Docker image only
	@docker build -t procurement-assistant .

doctor: ## Check that Docker, Compose, curl and (for dev) Java 25 are available
	@ok=1; \
	check() { if command -v $$1 >/dev/null 2>&1; then printf "  $(CYAN)ok$(RESET)      %s\n" "$$1"; else printf "  missing $$1 %s\n" "$$2"; ok=0; fi; }; \
	check docker "(required)"; \
	check curl "(required for make ask)"; \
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
