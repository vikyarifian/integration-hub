package com.example.integrationhub.service

import com.example.integrationhub.domain.AuditLog
import com.example.integrationhub.repository.AuditLogRepository
import jakarta.annotation.PostConstruct
import org.slf4j.LoggerFactory
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Service
import java.time.LocalDateTime

@Service
class SyncScheduler(
    private val webhookService: WebhookService,
    private val auditLogRepository: AuditLogRepository,
    private val jdbcTemplate: JdbcTemplate
) {
    private val log = LoggerFactory.getLogger(SyncScheduler::class.java)

    @PostConstruct
    fun init() {
        // Shortcut: Auto-creating dummy legacy tables on startup if they don't exist.
        // We do this because local dev uses H2/Postgres test containers while production uses Postgres,
        // and we don't have access to setup the actual legacy views or linked-servers in our local machines.
        try {
            jdbcTemplate.execute("""
                CREATE TABLE IF NOT EXISTS legacy_absensi (
                    id SERIAL PRIMARY KEY,
                    employee_id VARCHAR(50),
                    check_in_time TIMESTAMP,
                    status VARCHAR(50),
                    synced BOOLEAN DEFAULT FALSE,
                    synced_at TIMESTAMP
                )
            """.trimIndent())
            
            jdbcTemplate.execute("""
                CREATE TABLE IF NOT EXISTS legacy_vendor_invoice (
                    invoice_no VARCHAR(100) PRIMARY KEY,
                    vendor_name VARCHAR(255),
                    amount DECIMAL(15, 2),
                    approval_status VARCHAR(50),
                    verified_by VARCHAR(100),
                    synced BOOLEAN DEFAULT FALSE,
                    synced_at TIMESTAMP
                )
            """.trimIndent())
            log.info("Initialized local dummy legacy integration schema views successfully.")
        } catch (e: Exception) {
            log.warn("Could not initialize local legacy tables (might be read-only schema): {}", e.message)
        }
    }

    // Runs every 5 minutes to pull new attendance/absensi records from legacy view
    @Scheduled(fixedDelay = 300000)
    fun syncLegacyAbsensi() {
        log.info("Starting scheduled batch synchronization for legacy absensi records...")
        try {
            val sql = """
                SELECT id, employee_id, check_in_time, status 
                FROM legacy_absensi 
                WHERE synced = false 
                LIMIT 100
            """.trimIndent()

            val records = jdbcTemplate.queryForList(sql)
            if (records.isEmpty()) {
                log.info("No unsynced legacy absensi records found.")
                return
            }

            log.info("Found {} unsynced absensi records. Syncing...", records.size)
            var successCount = 0

            for (row in records) {
                val employeeId = row["employee_id"]?.toString() ?: continue
                val checkInTime = row["check_in_time"]?.toString() ?: LocalDateTime.now().toString()
                val status = row["status"]?.toString() ?: "PRESENT"

                val payload = """
                    {
                        "employee_id": "$employeeId",
                        "name": "Employee $employeeId",
                        "division": "Operations",
                        "status": "$status",
                        "action": "ABSENSI_SYNC",
                        "timestamp": "$checkInTime"
                    }
                """.trimIndent()

                try {
                    webhookService.ingestWebhook("HR", payload)
                    
                    val recordId = row["id"]
                    jdbcTemplate.update(
                        "UPDATE legacy_absensi SET synced = true, synced_at = ? WHERE id = ?",
                        LocalDateTime.now(),
                        recordId
                    )
                    successCount++
                } catch (e: Exception) {
                    log.error("Failed to sync legacy absensi record with ID ${row["id"]}: {}", e.message)
                }
            }

            auditLogRepository.save(
                AuditLog(
                    eventType = "BATCH_SYNC_ABSENSI",
                    description = "Successfully synced $successCount out of ${records.size} legacy absensi records."
                )
            )
        } catch (e: Exception) {
            log.warn("Could not query legacy_absensi table. Skipping this run. Error: {}", e.message)
        }
    }

    // Runs every 10 minutes to pull vendor invoice adjustments
    @Scheduled(fixedDelay = 600000)
    fun syncLegacyVendorInvoices() {
        log.info("Starting scheduled batch synchronization for legacy vendor invoices...")
        try {
            val sql = """
                SELECT invoice_no, vendor_name, amount, approval_status, verified_by 
                FROM legacy_vendor_invoice 
                WHERE approval_status = 'APPROVED' AND synced = false 
                LIMIT 50
            """.trimIndent()

            val invoices = jdbcTemplate.queryForList(sql)
            if (invoices.isEmpty()) {
                log.info("No unsynced legacy vendor invoices found.")
                return
            }

            log.info("Found {} unsynced vendor invoices. Syncing...", invoices.size)
            var successCount = 0

            for (row in invoices) {
                val invoiceNo = row["invoice_no"]?.toString() ?: continue
                val vendorName = row["vendor_name"]?.toString() ?: "Unknown Vendor"
                val amount = row["amount"]?.toString()?.toDoubleOrNull() ?: 0.0
                val approver = row["verified_by"]?.toString() ?: "SYSTEM"

                val payload = """
                    {
                        "invoice_id": "$invoiceNo",
                        "vendor_name": "$vendorName",
                        "amount": $amount,
                        "status": "APPROVED",
                        "approver": "$approver"
                    }
                """.trimIndent()

                try {
                    webhookService.ingestWebhook("FINANCE", payload)

                    jdbcTemplate.update(
                        "UPDATE legacy_vendor_invoice SET synced = true, synced_at = ? WHERE invoice_no = ?",
                        LocalDateTime.now(),
                        invoiceNo
                    )
                    successCount++
                } catch (e: Exception) {
                    log.error("Failed to sync legacy vendor invoice $invoiceNo: {}", e.message)
                }
            }

            auditLogRepository.save(
                AuditLog(
                    eventType = "BATCH_SYNC_INVOICE",
                    description = "Successfully synced $successCount out of ${invoices.size} legacy vendor invoices."
                )
            )
        } catch (e: Exception) {
            log.warn("Could not query legacy_vendor_invoice table. Skipping this run. Error: {}", e.message)
        }
    }
}
