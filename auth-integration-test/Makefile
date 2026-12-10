SHELL := /bin/bash
.ONESHELL:
.PHONY: suite up test down
COMPOSE := docker compose --env-file $(firstword $(wildcard .env) .env.example)

suite:
	set -euo pipefail
	trap '$(MAKE) down' EXIT
	$(MAKE) up
	$(MAKE) test

up:
	$(COMPOSE) up -d --wait

test:
	cd .. && AUTH_INTEGRATION_TEST=true ./gradlew :test --rerun --tests 'de.fraunhofer.aisec.glue.auth.AuthIntegrationTest'

down:
	$(COMPOSE) down -v
