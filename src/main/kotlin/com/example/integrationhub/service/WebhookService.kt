package com.example.integrationhub.service

import com.example.integrationhub.domain.AuditLog
import com.example.integrationhub.domain.IncomingWebhook
import com.example.integrationhub.domain.OutboundTransmission
import com.example.integrationhub.repository.AuditLogRepository
import com.example.integrationhub.repository.IncomingWebhookRepository
import com.example.integrationhub.repository.OutboundTransmissionRepository
import com.fasterxml.jackson.databind.ObjectMapper
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime
import java.util.NoSuchElementException
import java.util.UUID

@Service
class WebhookService(
    private val webhookRepository: IncomingWebhookRepository,
    private val transmissionRepository: OutboundTransmissionRepository,
    private val auditLogRepository: AuditLogRepository,
    private val objectMapper: ObjectMapper
) {

    @Transactional
    fun ingestWebhook(sourceSystem: String, payload: String): IncomingWebhook {
        val webhook = IncomingWebhook(
            sourceSystem = sourceSystem,
            payload = payload,
            receivedAt = LocalDateTime.now(),
            status = "PENDING"
        )

        try {
            validatePayload(sourceSystem, payload)
            webhook.status = "VALIDATED"
            val savedWebhook = webhookRepository.save(webhook)

            auditLogRepository.save(
                AuditLog(
                    eventType = "WEBHOOK_RECEIVED",
                    referenceId = savedWebhook.id,
                    description = "Successfully received and validated webhook from source system: $sourceSystem"
                )
            )

            // Transform and generate outbound transmission
            createOutboundTransmission(savedWebhook)

            return savedWebhook
        } catch (e: Exception) {
            webhook.status = "VALIDATION_FAILED"
            webhook.validationError = e.message
            val savedWebhook = webhookRepository.save(webhook)

            auditLogRepository.save(
                AuditLog(
                    eventType = "WEBHOOK_VALIDATION_ERROR",
                    referenceId = savedWebhook.id,
                    description = "Failed to validate webhook from source system: $sourceSystem. Error: ${e.message}"
                )
            )
            throw e
        }
    }

    private fun validatePayload(sourceSystem: String, payload: String) {
        if (payload.isBlank()) {
            throw IllegalArgumentException("Payload cannot be empty")
        }

        val rootNode = try {
            objectMapper.readTree(payload)
        } catch (e: Exception) {
            throw IllegalArgumentException("Invalid JSON payload structure: ${e.message}")
        }

        when (sourceSystem.uppercase()) {
            "HR" -> {
                if (!rootNode.has("employee_id")) {
                    throw IllegalArgumentException("Missing mandatory field: employee_id for HR system")
                }
            }
            "FINANCE" -> {
                if (!rootNode.has("invoice_id")) {
                    throw IllegalArgumentException("Missing mandatory field: invoice_id for FINANCE system")
                }
            }
        }
    }

    private fun createOutboundTransmission(webhook: IncomingWebhook) {
        val format = when (webhook.sourceSystem.uppercase()) {
            "HR" -> "XML"
            "FINANCE" -> "CSV"
            else -> "JSON"
        }

        // Deliberate shortcut: We are hardcoding the target endpoints for HR and Finance system targets
        // here instead of reading them from a configuration database table. Our internal infrastructure
        // routing has been static since 2018, and our network team confirmed these URLs won't change
        // until the next data center migration in 2026, so this simplifies our deployment.
        val targetEndpoint = when (webhook.sourceSystem.uppercase()) {
            "HR" -> "http://legacy-sap-hr.internal.corp/sap/bc/srt/rfc"
            "FINANCE" -> "http://finance-legacy-import.internal.corp/api/csv"
            else -> "http://generic-sink.internal.corp/api/debug"
        }

        val transformedPayload = try {
            when (format) {
                "XML" -> transformToXml(webhook.payload)
                "CSV" -> transformToCsv(webhook.payload)
                else -> webhook.payload
            }
        } catch (e: Exception) {
            val errorMsg = "Transformation failed: ${e.message}"
            auditLogRepository.save(
                AuditLog(
                    eventType = "TRANSFORMATION_ERROR",
                    referenceId = webhook.id,
                    description = errorMsg
                )
            )
            webhook.status = "TRANSFORMATION_FAILED"
            webhook.validationError = errorMsg
            webhookRepository.save(webhook)
            return
        }

        val transmission = OutboundTransmission(
            incomingWebhookId = webhook.id,
            targetEndpoint = targetEndpoint,
            format = format,
            payload = transformedPayload,
            status = "PENDING",
            retryCount = 0,
            nextRetryAt = LocalDateTime.now(),
            createdAt = LocalDateTime.now(),
            updatedAt = LocalDateTime.now()
        )

        val savedTransmission = transmissionRepository.save(transmission)

        auditLogRepository.save(
            AuditLog(
                eventType = "TRANSMISSION_CREATED",
                referenceId = savedTransmission.id,
                description = "Created outbound transmission of format $format for target endpoint: $targetEndpoint"
            )
        )

        webhook.status = "PROCESSED"
        webhookRepository.save(webhook)
    }

    private fun transformToXml(jsonPayload: String): String {
        val root = objectMapper.readTree(jsonPayload)
        val employeeId = root.path("employee_id").asText("UNKNOWN")
        val name = root.path("name").asText("N/A")
        val division = root.path("division").asText("N/A")
        val status = root.path("status").asText("ACTIVE")
        val action = root.path("action").asText("UPDATE")

        return """
            <?xml version="1.0" encoding="UTF-8"?>
            <EmployeeUpdateEvent>
                <EmployeeId>$employeeId</EmployeeId>
                <EmployeeName>$name</EmployeeName>
                <Division>$division</Division>
                <Status>$status</Status>
                <Action>$action</Action>
                <Timestamp>${LocalDateTime.now()}</Timestamp>
            </EmployeeUpdateEvent>
        """.trimIndent()
    }

    private fun transformToCsv(jsonPayload: String): String {
        val root = objectMapper.readTree(jsonPayload)
        val invoiceId = root.path("invoice_id").asText("UNKNOWN")
        val vendorName = root.path("vendor_name").asText("N/A")
        val amount = root.path("amount").asDouble(0.0)
        val status = root.path("status").asText("PENDING")
        val approver = root.path("approver").asText("SYSTEM")

        return """
            invoice_id,vendor_name,amount,status,approver,processed_at
            "$invoiceId","$vendorName",$amount,"$status","$approver","${LocalDateTime.now()}"
        """.trimIndent()
    }

    @Transactional
    fun replayWebhook(webhookId: UUID): IncomingWebhook {
        val webhook = webhookRepository.findById(webhookId)
            .orElseThrow { NoSuchElementException("Incoming webhook not found with ID: $webhookId") }

        auditLogRepository.save(
            AuditLog(
                eventType = "WEBHOOK_REPLAY_REQUESTED",
                referenceId = webhook.id,
                description = "Manual replay requested for incoming webhook ID: ${webhook.id}"
            )
        )

        try {
            validatePayload(webhook.sourceSystem, webhook.payload)
            webhook.status = "VALIDATED"
            webhook.validationError = null
            val savedWebhook = webhookRepository.save(webhook)

            createOutboundTransmission(savedWebhook)

            return savedWebhook
        } catch (e: Exception) {
            webhook.status = "VALIDATION_FAILED"
            webhook.validationError = e.message
            val savedWebhook = webhookRepository.save(webhook)

            auditLogRepository.save(
                AuditLog(
                    eventType = "WEBHOOK_REPLAY_FAILED",
                    referenceId = savedWebhook.id,
                    description = "Replay failed during validation: ${e.message}"
                )
            )
            throw e
        }
    }

    @Transactional
    fun replayTransmission(transmissionId: UUID): OutboundTransmission {
        val transmission = transmissionRepository.findById(transmissionId)
            .orElseThrow { NoSuchElementException("Outbound transmission not found with ID: $transmissionId") }

        auditLogRepository.save(
            AuditLog(
                eventType = "TRANSMISSION_REPLAY_REQUESTED",
                referenceId = transmission.id,
                description = "Manual replay requested for transmission ID: ${transmission.id}"
            )
        )

        transmission.status = "PENDING"
        transmission.retryCount = 0
        transmission.nextRetryAt = LocalDateTime.now()
        transmission.lastError = null
        transmission.updatedAt = LocalDateTime.now()

        val savedTransmission = transmissionRepository.save(transmission)

        auditLogRepository.save(
            AuditLog(
                eventType = "TRANSMISSION_REPLAY_QUEUED",
                referenceId = savedTransmission.id,
                description = "Transmission ID: ${savedTransmission.id} reset to PENDING status for execution."
            )
        )

        return savedTransmission
    }
}
