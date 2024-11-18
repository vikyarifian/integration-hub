# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.0.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [1.0.0] - 2024-05-14

### Added
- Inbound webhook ingestion with token-based authorization and schema payload validation.
- Payload transformation pipeline supporting JSON to enterprise XML and CSV mappings (*surat_jalan*, *absensi*, vendor syncs).
- Outbound retry dispatcher engine with exponential backoff and dead-letter queue persistence.
- Scheduled batch jobs for periodic legacy database synchronization.
- REST Management API for monitoring transmission status, inspecting payloads, and triggering manual replays.
- Audit logging for entry events, processing status transitions, and dispatch outcomes.
- Prometheus metrics exported via Spring Boot Actuator for queue depth and latency tracking.

## [0.2.0] - 2024-04-22

### Added
- Core application setup using Kotlin 1.9 and Spring Boot 3.3.
- Liquibase database migration scripts for PostgreSQL 16 schema (`webhooks`, `delivery_logs`, `audit_trail`).
- Basic scheduled polling structure using Spring `@Scheduled` annotated workers.

## [0.1.0] - 2024-03-10

### Added
- Initial repository layout and technical scope specification.