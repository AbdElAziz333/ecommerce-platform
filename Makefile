# Gradle

# Build

build_discovery:
	cd backend && ./gradlew :discovery:build --console=plain
build_gateway:
	cd backend && ./gradlew :gateway:build --console=plain
build_product:
	cd backend && ./gradlew :product:build --console=plain
build_order:
	cd backend && ./gradlew :order:build --console=plain

build_apps: build_discovery build_gateway build_product build_order

# Run Locally

run_discovery:
	cd backend && ./gradlew :discovery:bootRun --args='--spring.profiles.active=local' --console=plain
run_gateway:
	cd backend && ./gradlew :gateway:bootRun --args='--spring.profiles.active=local' --console=plain
run_product:
	cd backend && ./gradlew :product:bootRun --args='--spring.profiles.active=local' --console=plain
run_order:
	cd backend && ./gradlew :order:bootRun --args='--spring.profiles.active=local' --console=plain

run_apps:
	cd backend && ./gradlew :discovery:bootRun --args='--spring.profiles.active=local' --console=plain & \
	cd backend && ./gradlew :gateway:bootRun  --args='--spring.profiles.active=local' --console=plain & \
	cd backend && ./gradlew :product:bootRun  --args='--spring.profiles.active=local' --console=plain & \
	cd backend && ./gradlew :order:bootRun    --args='--spring.profiles.active=local' --console=plain & \
	wait

# Run Tests

test_discovery:
	cd backend && ./gradlew :discovery:test -Dspring.profiles.active=test --console=plain
test_gateway:
	cd backend && ./gradlew :gateway:test -Dspring.profiles.active=test --console=plain
test_product:
	cd backend && ./gradlew :product:test -Dspring.profiles.active=test --console=plain
test_order:
	cd backend && ./gradlew :order:test -Dspring.profiles.active=test --console=plain

test_apps: test_discovery test_gateway test_product test_order

k6_gateway:
	k6 run backend/perf/gateway.js
k6_product:
	k6 run backend/perf/product.js
k6_order:
	k6 run backend/perf/order.js

run_k6: k6_gateway k6_product k6_order


# npm

run_npm:
	cd frontend && npm run dev

# Docker Build

docker_build_discovery:
	docker compose -f docker-compose.yaml build discovery
docker_build_product:
	docker compose -f docker-compose.yaml build product
docker_build_order:
	docker compose -f docker-compose.yaml build order
docker_build_gateway:
	docker compose -f docker-compose.yaml build gateway
docker_build_frontend:
	docker compose -f docker-compose.yaml build frontend

docker_build_backend: docker_build_discovery docker_build_product docker_build_order docker_build_gateway
docker_build_all: docker_build_discovery docker_build_product docker_build_order docker_build_gateway docker_build_frontend

# Docker Run

docker_run_discovery:
	docker compose -f docker-compose.yaml up discovery
docker_run_product:
	docker compose -f docker-compose.yaml up product
docker_run_order:
	docker compose -f docker-compose.yaml up order
docker_run_gateway:
	docker compose -f docker-compose.yaml up gateway
docker_run_frontend:
	docker compose -f docker-compose.yaml up frontend

docker_run_apps:
	docker compose -f docker-compose.yaml --profile app up
docker_run_dbs:
	docker compose -f docker-compose.yaml --profile database up

docker_run_all:
	docker compose -f docker-compose.yaml --profile all up

docker_down_apps:
	docker compose -f docker-compose.yaml --profile app down -v
docker_down_dbs:
	docker compose -f docker-compose.yaml --profile database down -v

docker_down_all:
	docker compose -f docker-compose.yaml --profile all down -v

# Docker Push

docker_push_discovery:
	docker push abdelaziz333/ecommerce-discovery:0.0.1
docker_push_gateway:
	docker push abdelaziz333/ecommerce-gateway:0.0.1
docker_push_product:
	docker push abdelaziz333/ecommerce-product:0.0.1
docker_push_order:
	docker push abdelaziz333/ecommerce-order:0.0.1

docker_push_all: docker_push_discovery docker_push_gateway docker_push_product docker_push_order
