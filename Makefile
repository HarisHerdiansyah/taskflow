-include .env
export

.PHONY: infra-up infra-down infra-reset dev-api dev-web api-sync test-api lint-web build-web

infra-up:
	docker compose up -d

infra-down:
	docker compose down

infra-reset:
	docker compose down -v

dev-api:
	cd taskflowapi && ./mvnw spring-boot:run

dev-web:
	pnpm --dir web dev

api-sync:
	mkdir -p web/lib/api
	curl -sf http://localhost:8080/v3/api-docs -o web/lib/api/openapi.json
	pnpm --dir web exec openapi-ts

test-api:
	cd taskflowapi && ./mvnw test

lint-web:
	pnpm --dir web lint && pnpm --dir web exec tsc --noEmit

build-web:
	pnpm --dir web build

