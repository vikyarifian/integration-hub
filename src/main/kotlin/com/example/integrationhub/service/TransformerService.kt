package com.example.integrationhub.service

import com.fasterxml.jackson.databind.ObjectMapper
import org.springframework.stereotype.Service
import java.time.LocalDateTime

@Service
class TransformerService(private val objectMapper: ObjectMapper) {

    fun transformToXml(jsonPayload: String): String {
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

    fun transformToCsv(jsonPayload: String): String {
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
}
