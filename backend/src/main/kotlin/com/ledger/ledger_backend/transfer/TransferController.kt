package com.ledger.ledger_backend.transfer

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.responses.ApiResponses
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@Tag(name = "Transfers")
@RestController
@RequestMapping("/api/transfers")
class TransferController(
    private val transferService: TransferService,
    private val idempotentExecutor: IdempotentExecutor,
) {

    @Operation(
        summary = "Transfer money between two user accounts",
        description = "Send an Idempotency-Key header to make retries safe. Repeating a request with " +
                "the same key and parameters returns the original result with 200 and an " +
                "Idempotent-Replayed header.",
    )
    @ApiResponses(
        ApiResponse(responseCode = "201", description = "Transfer completed"),
        ApiResponse(responseCode = "200", description = "Replay of an earlier request with the same key"),
        ApiResponse(responseCode = "400", description = "Invalid request"),
        ApiResponse(responseCode = "404", description = "Account not found"),
        ApiResponse(
            responseCode = "422",
            description = "Insufficient funds, currency mismatch, or key reused with different parameters",
        ),
        ApiResponse(responseCode = "503", description = "Account busy, retry shortly"),
    )
    @PostMapping
    fun transfer(
        @Parameter(description = "Unique key of 1 to 64 characters that makes retries safe")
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