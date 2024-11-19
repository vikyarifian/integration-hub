# Integration Hub (`integration-hub`)

`integration-hub` is an internal integration service built to synchronize employee, vendor, and transactional data between corporate legacy databases (SQL Server, PostgreSQL) and third-party webhooks/internal business applications (e.g., HRIS, procurement, warehouse systems).

It handles background queue processing, payload transformations (JSON to legacy enterprise XML / CSV), delivery retries with exponential backoff, dead-letter storage, and dispatch tracking to eliminate manual data re-entry across corporate departments.


## Features

- **Inbound Webhook Ingestion**: Token-authenticated REST endpoints with schema validation.
- **Payload Transformation**: Configurable mapping pipelines converting incoming JSON payloads into enterprise XML or legacy CSV formats (e.g., *surat_jalan* dispatches, *absensi* syncs).
- **Event Delivery Engine**: Exponential backoff retry handling with configurable attempt limits and dead-letter routing.
- **Scheduled Batch Synchronization**: Background sync tasks querying legacy databases and dispatching updates to modern web services.
- **Management REST API**: Delivery status tracking, detailed payload inspection, and manual message replay for failed dispatches.
- **Audit Logging & Metrics**: Operations logging for security audits and Micrometer metrics for queue depth and execution latency.

## Tech Stack

- **Language**: Kotlin 1.9
- **Framework**: Spring Boot 3.3
- **Database**: PostgreSQL 16
- **Build System**: Gradle (Kotlin DSL)

## Quick Start / Local Setup

### Prerequisites

- JDK 17 or higher
- PostgreSQL 16 running locally or via Docker

### Configuration

Update `src/main/resources/application.yml` or set environment variables for local database connection:

```yaml
spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/integration_hub
    username: postgres
    password: postgres_password
```

> *Note: For local development, database credentials are explicitly declared in application-local.yml to skip setting up local secret vaults; production environments override this using environment variables supplied by deployment scripts.*

### Running locally

1. Start a local PostgreSQL 16 container:
   ```bash
   docker run -d --name integration-hub-db -p 5432:5432 -e POSTGRES_DB=integration_hub -e POSTGRES_PASSWORD=postgres_password postgres:16-alpine
   ```

2. Run database migrations and start the application:
   ```bash
   ./gradlew bootRun --args='--spring.profiles.active=local'
   ```

### Docker Container Build

To build a deployable container image for host deployment:

```bash
docker build -t integration-hub:latest .
```

Deployable as a standalone Docker container proxying behind corporate Nginx gateways.