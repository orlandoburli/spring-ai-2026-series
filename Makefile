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
OLLAMA       ?=                         ## Where Ollama runs: native or docker (empty: native on macOS, docker elsewhere)
OLLAMA_THINK ?= false                   ## Let thinking models (qwen3) reason before answering; slower first token
BASE_URL     ?= http://localhost:8080   ## Where `make ask` sends questions
Q            ?=                         ## Question for `make ask` / `make ask-json`
FROM         ?=                         ## First publication date for `make contracts` (yyyy-MM-dd; default: 7 days before TO)
TO           ?=                         ## Last publication date for `make contracts` (yyyy-MM-dd; default: yesterday)
CNPJ         ?=                         ## Only contracts of this agency (14-digit CNPJ) for `make contracts`
SERVICE      ?= app                     ## Compose service for `make logs` (app, ollama, ollama-pull)
COMPOSE      ?= docker compose          ## Compose command

# Make keeps the spaces before a trailing comment in a value; strip them.
override OLLAMA_MODEL := $(strip $(OLLAMA_MODEL))
override OLLAMA       := $(strip $(OLLAMA))
override OLLAMA_THINK := $(strip $(OLLAMA_THINK))
override BASE_URL     := $(strip $(BASE_URL))
override Q            := $(strip $(Q))
override FROM         := $(strip $(FROM))
override TO           := $(strip $(TO))
override CNPJ         := $(strip $(CNPJ))
override SERVICE      := $(strip $(SERVICE))
override COMPOSE      := $(strip $(COMPOSE))

export OLLAMA_MODEL
export OLLAMA_THINK

# Native Ollama on macOS by default: Docker Desktop on a Mac has no GPU access, so
# Ollama in a container runs on the CPU only. Elsewhere, Ollama runs in Docker.
ifeq ($(OLLAMA),)
  ifeq ($(shell uname -s),Darwin)
    override OLLAMA := native
  else
    override OLLAMA := docker
  endif
endif
ifeq ($(OLLAMA),docker)
  export COMPOSE_PROFILES := ollama
  export OLLAMA_BASE_URL  := http://ollama:11434
else ifeq ($(OLLAMA),native)
  export OLLAMA_BASE_URL  := http://host.docker.internal:11434
else
  $(error OLLAMA must be native or docker, not "$(OLLAMA)")
endif
NATIVE_OLLAMA_URL := http://localhost:11434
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
	@printf "$(DIM)Ollama: $(OLLAMA) at $(if $(filter native,$(OLLAMA)),$(NATIVE_OLLAMA_URL),Docker service ollama), model $(OLLAMA_MODEL), thinking $(OLLAMA_THINK)$(RESET)\n"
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
	@printf "  make start OLLAMA=docker OLLAMA_MODEL=qwen3:4b\n"
	@printf "  make ask Q=\"Explique o art. 75 da Lei 14.133\" OLLAMA_THINK=true\n"
	@printf "\nRun $(CYAN)make doctor$(RESET) to check prerequisites.\n"

##@ Run the stack
.PHONY: start stop restart status logs clean
start: env ollama ## Make sure Ollama and the model are ready, build and start the app, wait until ready
	@echo "Building and starting the app (first run takes a few minutes)..."
	@$(COMPOSE) up --build -d app
	@printf "Waiting for $(BASE_URL) "
	@for i in $$(seq 1 120); do \
	  code=$$(curl -s -o /dev/null -w '%{http_code}' $(BASE_URL)/ || true); \
	  if [ "$$code" != "000" ]; then printf "\nReady. Try: make ask Q=\"What is a pregão eletrônico?\"\n"; exit 0; fi; \
	  printf "."; sleep 5; \
	done; \
	printf "\nThe app did not start in time. See: make logs\n" >&2; exit 1

stop: ## Stop the stack (keeps the downloaded model)
	@$(COMPOSE) --profile ollama --profile worker down

restart: stop start ## Stop, rebuild and start again

status: ## Show the state of each container
	@$(COMPOSE) ps

logs: ## Follow logs of one service (SERVICE=app, or ollama/ollama-pull when OLLAMA=docker)
	@$(COMPOSE) logs -f $(SERVICE)

clean: ## Stop the stack, delete the downloaded model volume and the Maven build output
	@$(COMPOSE) --profile ollama --profile worker down --volumes
	@rm -rf target
	@echo "Removed containers, the Docker ollama volume and target/. Downloaded contracts in data/ and native Ollama models were kept."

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
ollama: env ## Make sure Ollama is running (native or Docker, see OLLAMA) and the model is pulled
ifeq ($(OLLAMA),native)
	@curl -sf $(NATIVE_OLLAMA_URL)/api/version >/dev/null || { \
	  printf "Native Ollama is not running at $(NATIVE_OLLAMA_URL).\n" >&2; \
	  printf "  Install it from https://ollama.com/download (or: brew install ollama),\n" >&2; \
	  printf "  open the Ollama app (or run: ollama serve), then run make start again.\n" >&2; \
	  printf "  To use Ollama in Docker instead (CPU only on macOS): make start OLLAMA=docker\n" >&2; \
	  exit 1; }
	@echo "Using native Ollama at $(NATIVE_OLLAMA_URL); pulling $(OLLAMA_MODEL) if needed..."
	@if command -v ollama >/dev/null 2>&1; then ollama pull $(OLLAMA_MODEL); \
	 else curl -sf $(NATIVE_OLLAMA_URL)/api/pull -d '{"model":"$(OLLAMA_MODEL)","stream":false}' >/dev/null; fi
else
	@echo "Using Ollama in Docker; pulling $(OLLAMA_MODEL) if needed..."
	@$(COMPOSE) up -d ollama
	@$(COMPOSE) run --rm ollama-pull
endif

dev: ollama ## Run the app on your machine against Ollama (fast restarts)
	@$(MVNW) spring-boot:run

build: ## Compile and package the app (skips tests)
	@$(MVNW) -B -q package -DskipTests
	@ls -1 target/*.jar

test: ## Compile and run the tests (no Ollama needed)
	@$(MVNW) -B verify

image: ## Build the Docker image only
	@docker build -t procurement-assistant .

doctor: ## Check Docker, Compose, curl, Ollama (native or Docker) and, for dev, Java 25
	@ok=1; \
	check() { if command -v $$1 >/dev/null 2>&1; then printf "  $(CYAN)ok$(RESET)      %s\n" "$$1"; else printf "  missing $$1 %s\n" "$$2"; ok=0; fi; }; \
	check docker "(required)"; \
	check curl "(required for make ask)"; \
	if [ "$(OLLAMA)" = native ]; then \
	  if curl -sf $(NATIVE_OLLAMA_URL)/api/version >/dev/null 2>&1; then printf "  $(CYAN)ok$(RESET)      native Ollama at %s\n" "$(NATIVE_OLLAMA_URL)"; \
	  else printf "  missing native Ollama at $(NATIVE_OLLAMA_URL): install from https://ollama.com/download and open it (or use OLLAMA=docker)\n"; ok=0; fi; \
	else printf "  $(CYAN)ok$(RESET)      Ollama runs in Docker (OLLAMA=docker)\n"; fi; \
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
