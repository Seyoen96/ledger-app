package com.ledger.ledger_backend.transfer

import jakarta.validation.Valid
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/accounts/{accountId}")
class FundsController(
    private val transferService: TransferService,
    private val idempotentExecutor: IdempotentExecutor,
) {

    @PostMapping("/deposits")
    fun deposit(
        @PathVariable accountId: Long,
        @RequestHeader("Idempotency-Key", required = false) idempotencyKey: String?,
        @Valid @RequestBody request: AmountRequest,
    ): ResponseEntity<Any> {
        val key = normalizeIdempotencyKey(idempotencyKey)
        return idempotentExecutor
            .run(key) { transferService.deposit(accountId, request.amount, key) }
            .toHttpResponse()
    }

    @PostMapping("/withdrawals")
    fun withdraw(
        @PathVariable accountId: Long,
        @RequestHeader("Idempotency-Key", required = false) idempotencyKey: String?,
        @Valid @RequestBody request: AmountRequest,
    ): ResponseEntity<Any> {
        val key = normalizeIdempotencyKey(idempotencyKey)
        return idempotentExecutor
            .run(key) { transferService.withdraw(accountId, request.amount, key) }
            .toHttpResponse()
    }
}