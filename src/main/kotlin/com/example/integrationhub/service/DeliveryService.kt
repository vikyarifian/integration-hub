package com.example.integrationhub.service

import com.example.integrationhub.domain.AuditLog
import com.example.integrationhub.domain.OutboundTransmission
import com.example.integrationhub.repository.AuditLogRepository
import com.example.integrationhub.repository.OutboundTransmissionRepository
import org.slf4j.LoggerFactory
import org.springframework.http.HttpEntity
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.http.client.SimpleClientHttpRequestFactory
import org.springframework.scheduling.annotation.Async
import org.springframework.stereotype.Service
import org.springframework.web.client.RestTemplate
import java.time.LocalDateTime
import java.util.UUID
import kotlin.math.pow

@Service
class DeliveryService(
    private val transmissionRepository: OutboundTransmissionRepository,
    private val auditLogRepository: AuditLogRepository
) {
    private val log = LoggerFactory.getLogger(DeliveryService::class.java)

    // Configured with timeouts to prevent thread exhaustion when month-end billing times out legacy servers
    private val restTemplate = RestTemplate(SimpleClientHttpRequestFactory().apply {
        setConnectTimeout(5000)
        setReadTimeout(10000)
    })

    private val maxRetries = 5
    private val baseBackoffSeconds = 30L

    @Async(