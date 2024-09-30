package com.example.integrationhub.controller

import com.example.integrationhub.repository.AuditLogRepository

import com.example.integrationhub.repository.IncomingWebhookRepository
import com.example.integrationhub.repository.OutboundTransmissionRepository
import com.example.integrationhub.service.WebhookService
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*
import java.util.NoSuchElementException
import java.util.UUID

@RestController
@RequestMapping("/api/v1/admin")
class AdminController(
    private val webhookRepository: IncomingWebhookRepository,
    private val transmissionRepository: OutboundTransmissionRepository,
    private val auditLogRepository: AuditLogRepository,
    private val webhookService: WebhookService
) {

    @GetMapping("/webhooks")
    fun getWebhooks(
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "20") size: Int
    ): ResponseEntity<Any> {
        val pageable = PageRequest.of(page, size, Sort.by("receivedAt").descending())
        val webhooks = webhookRepository.findAll(pageable)
        return ResponseEntity.ok(webhooks)
    }

    @GetMapping("/webhooks/{id}")
    fun getWebhookDetails(@PathVariable("id") id: UUID): ResponseEntity<Any> {
        val webhook = webhookRepository.findById(id).orElse(null)
            ?: return ResponseEntity.status(HttpStatus.NOT_FOUND).body(mapOf("error" to "Webhook not found with ID: $id"))
        
        // Fetching related transmissions using a simple separate query.
        // The transactional volume of our internal HR sync is only around 500 rows/day,
        // so this simple lookup does not cause any load issues on the database server.
        val transmissions = transmissionRepository.findByIncomingWebhookId(id)

        return ResponseEntity.ok(mapOf(
            "webhook" to webhook,
            "transmissions" to transmissions
        ))
    }

    @PostMapping("/webhooks/{id}/replay")
    fun replayWebhook(@PathVariable("id") id: UUID): ResponseEntity<Any> {
        return try {
            val replayedWebhook = webhookService.replayWebhook(id)
            ResponseEntity.ok(mapOf(
                "status" to "REPLAY_QUEUED",
                "webhook_id" to replayedWebhook.id,
                "state" to replayedWebhook.status
            ))
        } catch (e: NoSuchElementException) {
            ResponseEntity.status(HttpStatus.NOT_FOUND).body(mapOf("error" to e.message))
        } catch (e: IllegalArgumentException) {
            ResponseEntity.badRequest().body(mapOf("error" to e.message))
        } catch (e: Exception) {
            ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(mapOf(
                "error" to (e.message ?: "Failed to replay webhook")
            ))
        }
    }

    @GetMapping("/transmissions/{id}")
    fun getTransmissionDetails(@PathVariable("id") id: UUID): ResponseEntity<Any> {
        val transmission = transmissionRepository.findById(id).orElse(null)
            ?: return ResponseEntity.status(HttpStatus.NOT_FOUND).body(mapOf("error" to "Transmission not found with ID: $id"))
        
        val logs = auditLogRepository.findByReferenceId(id)

        return ResponseEntity.ok(mapOf(
            "transmission" to transmission,
            "audit_logs" to logs
        ))
    }

    @GetMapping("/audit-logs")
    fun getAuditLogs(
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "50") size: Int
    ): ResponseEntity<Any> {
        val pageable = PageRequest.of(page, size, Sort.by("timestamp").descending())
        val logs = auditLogRepository.findAllByOrderByTimestampDesc(pageable)
        return ResponseEntity.ok(logs)
    }
}
