# E-commerce Platform

A single-tenant microservices e-commerce platform built with **Java / Spring Boot** on the backend and **ReactJS** on the frontend.

## Key Highlights & Architecture

* **Microservices Ecosystem:** Architected a single-tenant microservices setup (`discovery`, `gateway`, `product`, `order`) using **Spring Cloud Gateway** and **Eureka** for routing, service discovery, and RESTful inter-service communication.
* **Security & Auth:** Implemented authentication and authorization with **Spring Security**, **BCrypt**, **JWT**, and **Role-Based Access Control (RBAC)**.
* **Data & Caching:** Persisted relational data in **PostgreSQL** and integrated **Redis** caching alongside HTTP response compression for low-latency reads.
* **CI/CD & Containerization:** Containerized services with **Docker** and automated build, test, and container image workflows with **GitHub Actions**.
* **Testing & Documentation:** Built unit, integration, and load tests using **JUnit 5**, **Mockito**, **Testcontainers**, and **k6**, supported by **Mermaid.js** architecture, ERD, and sequence diagrams.

## Tech Stack

* **Languages:** Java, SQL, Bash
* **Backend:** Spring Boot, Spring Data JPA, Spring Cloud (Gateway, Eureka), Spring Security, REST APIs, JWT (RBAC)
* **Frontend:** ReactJS
* **Databases & Caching:** PostgreSQL, Redis
* **DevOps & Cloud:** Git & GitHub, Docker, Docker Compose, GitHub Actions, Make, Linux (Ubuntu)
* **Testing & Quality:** JUnit 5, Mockito, Testcontainers, k6

## Project Structure

```text
ecommerce-platform/
├── backend/              # Spring Boot microservices (discovery, gateway, product, order) & k6 scripts
├── frontend/             # ReactJS web application
├── docs/                 # Mermaid.js diagrams (ERD, C4, sequence)
├── docker-compose.yaml   # Multi-profile Docker Compose configuration (database, app, all)
└── Makefile              # Automation targets for Gradle, npm, Docker, and k6
```

## Installation & Running

### Prerequisites

* **Git**, and **Docker** installed:
  ```bash
  docker --version
  ```
* **Java** (with `./gradlew` wrapper) and **Node.js / npm** if running services locally outside Docker.

### 1. Clone the Repository

```bash
git clone https://github.com/AbdElAziz333/ecommerce-platform.git
cd ecommerce-platform
```

### 2. Full Stack with Docker Compose (Recommended)

Build the Docker images locally from source and run the stack using Docker Compose profiles:

1. **Build all service images** (`discovery`, `product`, `order`, `gateway`, `frontend`):
   ```bash
   make docker_build_all
   ```
   *(Or build only the backend services with `make docker_build_backend`.)*

2. **Start the entire stack** (databases, backend microservices, and frontend via `--profile all`):
   ```bash
   make docker_run_all
   ```
   *(Alternatively, start databases first with `make docker_run_dbs`, wait until healthy, and then start the apps with `make docker_run_apps`.)*

3. **Stop services and clean up containers & volumes:**
   ```bash
   make docker_down_all
   ```
   *(Note: `docker_down_*` targets pass `-v`, which removes named/anonymous Docker volumes.)*

### 3. Hybrid Local Development (Databases in Docker, Apps Locally)

Run PostgreSQL and Redis in Docker while running the Spring Boot microservices (`local` Spring profile) and React dev server directly on your host:

1. **Start the databases in Docker:**
   ```bash
   make docker_run_dbs
   ```
   Wait until the database containers finish initializing.

2. **Build and run the backend microservices locally:**
   ```bash
   make build_apps
   make run_apps
   ```
   *(You can also run individual services with `make run_discovery`, `make run_gateway`, `make run_product`, or `make run_order`.)*

3. **Run the frontend development server:**
   ```bash
   make run_npm
   ```

## Testing & Performance

### Unit & Integration Tests (`test` Spring profile)

Run the Gradle test suites (JUnit 5, Mockito, Testcontainers) across all microservices:

```bash
make test_apps
```

Or run tests for an individual service:

```bash
make test_discovery
make test_gateway
make test_product
make test_order
```

### Load Testing with k6

With the services running, execute the k6 performance test suites (`backend/perf/`):

```bash
make run_k6
```

Or run individual service benchmarks:

```bash
make k6_gateway
make k6_product
make k6_order
```

## Makefile Quick Reference

| Category | Command | Description |
| :--- | :--- | :--- |
| **Gradle Build** | `make build_apps` | Builds `discovery`, `gateway`, `product`, and `order` |
| **Local Run** | `make run_apps` / `make run_npm` | Runs all backend services (`local` profile) / starts React dev server |
| **Testing** | `make test_apps` / `make run_k6` | Runs Gradle unit/integration tests / runs k6 load tests |
| **Docker Build** | `make docker_build_all` | Builds all backend and frontend Docker images |
| **Docker Run** | `make docker_run_all` | Starts full stack (`--profile all`); also supports `docker_run_dbs` & `docker_run_apps` |
| **Docker Stop** | `make docker_down_all` | Stops containers and removes volumes (`down -v`); also supports `docker_down_dbs` & `docker_down_apps` |
| **Docker Push** | `make docker_push_all` | Pushes versioned backend images (`0.0.1`) to Docker Hub |

## CI/CD (GitHub Actions)

Workflows under `.github/workflows` handle automated builds, tests, and Docker image workflows on pushes and pull requests.
## Demo

<!-- Paste your GitHub-uploaded video URL (https://github.com/user-attachments/assets/...) or YouTube thumbnail link below -->
