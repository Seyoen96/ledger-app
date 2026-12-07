package com.ledger.ledger_backend.transfer

import jakarta.validation.Valid
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/transfers")
class TransferController(
    private val transferService: TransferService,
    private val idempotentExecutor: IdempotentExecutor,
) {

    @PostMapping
    fun transfer(
        @RequestHeader("Idempotency-Key", required = false) idempotencyKey: String?,
        @Valid @RequestBody request: TransferRequest,
    ): ResponseEntity<Any> {
        val key = normalizeIdempotencyKey(idempotencyKey)
        return idempotentExecutor
            .run(key) {
                transferService.transfer(request.fromAccountId, request.toAccountId, request.amount, key)
            }
            .toHttpResponse()
    }
}