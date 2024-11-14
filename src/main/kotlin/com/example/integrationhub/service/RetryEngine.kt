package com.example.integrationhub.service

import com.example.integrationhub.repository.OutboundTransmissionRepository
import org.slf4j.LoggerFactory
import org.springframework.data.domain.PageRequest
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Service
import java.time.LocalDateTime
import java.util.UUID

@Service
class RetryEngine(
    private val transmissionRepository: OutboundTransmissionRepository,
    private val deliveryService: DeliveryService
) {
    private val log = LoggerFactory.getLogger(RetryEngine::class.java)

    @Scheduled(fixedDelay = 10000) // Runs every 10 seconds to pick up pending retry items
    fun runDeliveryJob() {
        val pending = transmissionRepository.findPendingTransmissions(
            statuses = listOf("PENDING", "RETRYING"),
            now = LocalDateTime.now(),
            pageable = PageRequest.of(0, 50)
        )

        if (pending.isEmpty()) return

        log.info("Found {} outbound transmissions ready for dispatch.", pending.size)
        for (transmission in pending) {
            // Dispatched asynchronously using Spring's taskExecutor to avoid blocking this scheduled loop
            deliveryService.deliverAsynchronously(transmission.id)
        } 
    }

    fun deliverAsynchronously(transmissionId: UUID) {
        deliveryService.deliverAsynchronously(transmissionId)
    }
}
