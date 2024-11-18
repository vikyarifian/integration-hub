package com.example.integrationhub.repository

import com.example.integrationhub.domain.AuditLog
import com.example.integrationhub.domain.IncomingWebhook
import com.example.integrationhub.domain.OutboundTransmission
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository
import java.time.LocalDateTime
import java.util.UUID

@Repository
interface IncomingWebhookRepository : JpaRepository<IncomingWebhook, UUID> {
    fun findByStatus(status: String): List<IncomingWebhook>
}

@Repository
interface OutboundTransmissionRepository : JpaRepository<OutboundTransmission, UUID> {
    
    @Query("""
        SELECT o FROM OutboundTransmission o 
        WHERE o.status IN :statuses 
        AND (o.nextRetryAt IS NULL OR o.nextRetryAt <= :now)
        ORDER BY o.createdAt ASC
    """)
    fun findPendingTransmissions(
        @Param("statuses") statuses: List<String>,
        @Param("now") now: LocalDateTime,
        pageable: Pageable
    ): List<OutboundTransmission>

    fun findByIncomingWebhookId(incomingWebhookId: UUID): List<OutboundTransmission>

    fun countByStatus(status: String): Long

    // Using native query here because standard HQL/JPQL does not support EXTRACT EPOCH consistently 
    // across local development H2 databases and our actual PostgreSQL 16 server in the local VM.
    @Query(
        value = "SELECT COALESCE(AVG(EXTRACT(EPOCH FROM (updated_at - created_at))), 0.0) FROM outbound_transmissions WHERE status = 'SUCCESS'",
        nativeQuery = true
    )
    fun getAverageLatencySeconds(): Double
}

@Repository
interface AuditLogRepository : JpaRepository<AuditLog, UUID> {
    fun findByReferenceId(referenceId: UUID): List<AuditLog>
    fun findAllByOrderByTimestampDesc(pageable: Pageable): Page<AuditLog>
}
