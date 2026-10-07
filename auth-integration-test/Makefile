SHELL := /bin/bash
.ONESHELL:
.PHONY: suite up seed test down
TEST_CMD ?= sh ./seed/smoke-test.sh

suite: up
	set -euo pipefail
	trap '$(MAKE) down' EXIT
	$(MAKE) seed
	$(MAKE) test

up:
	docker compose up -d --wait

seed:
	docker compose run --rm seed

test:
	$(TEST_CMD)

down:
	docker compose down