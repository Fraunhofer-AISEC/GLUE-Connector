# Demo environment for the web UI: a provider and a peer connector (both without ATLS), the provider's own Docker
# daemon for pipelines, and the web UI. See compose.yml. Needs GNU make 3.82 or newer (gmake on macOS).
# Run it from this directory or with `gmake -C web-ui/demo <target>` from the repository root.
#
#   gmake up       build the images and start everything; the UI shows the provider
#   gmake example  negotiate POLICY from the peer with the provider and start its pipeline there
#   gmake down     remove all containers, networks, volumes and generated files
#   gmake clean    also remove all images and the UI build
#
# The ports and the policy can be overridden, e.g. `gmake up UI_PORT=8001` or `gmake example POLICY=<file>`.
# Only single-stage policies whose images are among the test containers work, such as the default. The multi-stage
# ones need a third connector and the ATLS CA certificate.

ifeq ($(filter oneshell,$(.FEATURES)),)
$(error This Makefile needs GNU make 3.82 or newer, e.g. gmake)
endif

DEMO := $(patsubst %/,%,$(dir $(abspath $(lastword $(MAKEFILE_LIST)))))
ROOT := $(abspath $(DEMO)/../..)

SHELL := bash
.SHELLFLAGS := -euo pipefail -c
.ONESHELL:

POLICY ?= $(ROOT)/test-containers/example-policy.json
CONNECTOR_IMAGE ?= glue-connector:dev
IMAGE_PREFIX ?= glue-demo
PROVIDER_PORT ?= 8090
PEER_PORT ?= 8091
UI_PORT ?= 8000
PLATFORM ?= linux/$(shell uname -m | sed 's/x86_64/amd64/;s/aarch64/arm64/')
TIMEOUT ?= 120

export CONNECTOR_IMAGE PROVIDER_PORT PEER_PORT UI_PORT

COMPOSE := docker compose -p glue-ui-demo -f $(DEMO)/compose.yml
DIND := $(COMPOSE) exec -T provider-docker
WORK := $(ROOT)/build/demo
PEER_API := http://localhost:$(PEER_PORT)/api/v1.0
PROVIDER_API := http://localhost:$(PROVIDER_PORT)/api/v1.0
# The provider as the peer reaches it
PROVIDER := http://provider:8444
TEST_IMAGES := proxy http-echo forwarder
# Marks the connector image, including older builds that a rebuild leaves untagged
LABEL := de.fraunhofer.aisec.glue.demo=true
PIPELINE_LABEL := de.fraunhofer.aisec.glue.pipeline.id
BASE_IMAGES := docker:29-dind nginx:1.29-alpine

.PHONY: help up image ui example down clean

help:
	@sed -n 's/^#   //p' $(firstword $(MAKEFILE_LIST))

# The test images are built inside the provider's Docker daemon, so they and their build cache go with its volume
up: image ui
	$(COMPOSE) up -d
	# Remove connector images that a rebuild replaced
	docker image prune -f --filter label=$(LABEL) >/dev/null
	echo "Waiting for the provider's Docker daemon and both connectors"
	for ((i = 1; ; i++)); do
		$(DIND) docker info >/dev/null 2>&1 && curl -sf $(PROVIDER_API)/pipelines >/dev/null &&
			curl -sf $(PEER_API)/pipelines >/dev/null && break
		((i < $(TIMEOUT))) || { echo "Timed out, see \`$(COMPOSE) logs\`" >&2; exit 1; }
		sleep 1
	done
	# A recreated provider does not recover the pipelines of the previous one, so remove them
	known=$$(curl -sSf $(PROVIDER_API)/pipelines | jq -r '.[].id')
	for list in "container ls -a" "network ls"; do
		$(DIND) docker $$list --filter label=$(PIPELINE_LABEL) --format '{{.ID}} {{.Label "$(PIPELINE_LABEL)"}}' |
			while read -r object pipeline; do
				grep -qxF "$$pipeline" <<< "$$known" || $(DIND) docker $${list%% *} rm -f $$object < /dev/null > /dev/null
			done
	done
	for image in $(TEST_IMAGES); do
		COPYFILE_DISABLE=1 tar -C $(ROOT)/test-containers/$$image -c . | $(DIND) docker build -q -t $(IMAGE_PREFIX)/$$image:latest - >/dev/null
	done
	echo "UI: http://localhost:$(UI_PORT)"

image:
	$(ROOT)/gradlew -q -p $(ROOT) jibDockerBuild --image=$(CONNECTOR_IMAGE) -Djib.from.platforms=$(PLATFORM) -Djib.container.labels=$(LABEL)

ui:
	[[ -d $(ROOT)/web-ui/node_modules ]] || npm --prefix $(ROOT)/web-ui ci
	npm --prefix $(ROOT)/web-ui run build

example:
	@mkdir -p $(WORK)
	# Name the test images the way the policy does and fill in their hashes
	vars=()
	for ref in $$(jq -r '[.. | objects | (."glue:image"? // ."http://fhg.de/glue/image"?) | strings] | unique[]' $(POLICY)); do
		name=$${ref##*/}
		name=$${name%%:*}
		$(DIND) docker tag $(IMAGE_PREFIX)/$$name:latest $$ref || { echo "No test image for $$ref" >&2; exit 1; }
		var=$$(tr 'a-z-' 'A-Z_' <<< "$$name")_HASH
		export "$$var=$$($(DIND) docker image inspect -f '{{.Id}}' $$ref)"
		vars+=("$$var")
	done
	# The agreement keeps the policy's ID, so make it unique to allow running the example repeatedly
	contract="$$(jq -r '."@id"' $(POLICY))-$$(date +%s)"
	envsubst "$$(printf '$${%s} ' "$${vars[@]}")" < $(POLICY) | jq --arg id "$$contract" '."@id" = $$id' > $(WORK)/policy.json

	id=$$(jq -c --arg peer $(PROVIDER) '{peer: $$peer, contractRequest: .}' $(WORK)/policy.json |
		curl -sSf -H 'Content-Type: application/json' -d @- $(PEER_API)/negotiations | jq -r .id)
	echo "Negotiation $$id started"
	for ((i = 1; ; i++)); do
		state=$$(curl -sSf $(PEER_API)/negotiations/$$id | jq -r .state)
		case $$state in
			FINALIZED) break ;;
			TERMINATED) echo "Negotiation $$id was terminated, see \`$(COMPOSE) logs\`" >&2; exit 1 ;;
		esac
		((i < $(TIMEOUT))) || { echo "Negotiation $$id is still $$state" >&2; exit 1; }
		sleep 1
	done
	echo "Negotiation $$id finalized with contract $$contract"

	# Request the pipeline of the first permission that deploys one
	jq -c --arg peer $(PROVIDER) --arg contract "$$contract" '
		def id: if type == "object" then ."@id" else . end;
		[.. | objects | select(has("odrl:target") and (tostring | contains("deployPipeline")))][0] as $$rule
		| {peer: $$peer, request: {contractId: $$contract, target: ($$rule."odrl:target" | id), action: ($$rule."odrl:action" | id)}}
	' $(WORK)/policy.json > $(WORK)/pipeline-request.json
	address=$$(curl -sSf -H 'Content-Type: application/json' -d @$(WORK)/pipeline-request.json $(PEER_API)/remote-pipelines |
		jq -r '.ports[0].hostAddress')
	echo "Pipeline started on the provider at $$address"
	echo "Sending \"Test\" through the pipeline: $$($(DIND) wget -qO- --post-data=Test http://$$address/echo)"

# Pipeline containers and the test images live in the provider's Docker daemon, whose volume goes with it
down:
	$(COMPOSE) down -v --remove-orphans
	docker image prune -f --filter label=$(LABEL) >/dev/null
	rm -rf $(WORK)

clean: down
	images=$$(docker image ls -q --filter label=$(LABEL) | sort -u)
	[[ -z $$images ]] || docker image rm -f $$images
	for image in $(BASE_IMAGES); do docker image rm $$image 2>/dev/null || true; done
	rm -rf $(ROOT)/web-ui/dist
