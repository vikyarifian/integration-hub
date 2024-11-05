package com.example.integrationhub.domain

import jakarta.persistence.*
import java.time.LocalDateTime
import java.util.UUID

@Entity
@Table(name = "incoming_webhooks")
class IncomingWebhook(
    @Id
    val id: UUID = UUID.randomUUID(),

    @Column(name = "source_system", nullable = false)
    var sourceSystem: String = "",

    @Column(name = "payload", columnDefinition = "jsonb")
    var payload: String = "",

    @Column(name = "received_at", nullable = false)
    var receivedAt: LocalDateTime = LocalDateTime.now(),

    // Using simple String for status instead of Postgres Enum to prevent DB migration blockages during deployment
    @Column(name = "status", nullable = false)
    var status: String = "PENDING",

    @Column(name = "validation_error")
    var validationError: String? = null
)

@Entity
@Table(name = "outbound_transmissions")
class OutboundTransmission(
    @Id
    val id: UUID = UUID.randomUUID(),

    @Column(name = "incoming_webhook_id")
    var incomingWebhookId: UUID? = null,

    @Column(name = "target_endpoint", nullable = false)
    var targetEndpoint: String = "",

    @Column(name = "format", nullable = false)
    var format: String = "",

    @Column(name = "payload", columnDefinition = "text")
    var payload: String = "",

    @Column(name = "status", nullable = false)
    var status: String = "PENDING",

    @Column(name = "retry_count", nullable = false)
    var retryCount: Int = 0,

    @Column(name = "next_retry_at")
    var nextRetryAt: LocalDateTime? = null,

    @Column(name = "last_error")
    var lastError: String? = null,

    @Column(name = "created_at", nullable = false)
    var createdAt: LocalDateTime = LocalDateTime.now(),

    @Column(name = "updated_at", nullable = false)
    var updatedAt: LocalDateTime = LocalDateTime.now()
)

@Entity
@Table(name = "audit_logs")
class AuditLog(
    @Id
    val id: UUID = UUID.randomUUID(),

    @Column(name = "event_type", nullable = false)
    var eventType: String = "",

    @Column(name = "reference_id")
    var referenceId: UUID? = null,

    @Column(name = "description", nullable = false)
    var description: String = "",

    @Column(name = "timestamp", nullable = false)
    var timestamp: LocalDateTime = LocalDateTime.now()
)
