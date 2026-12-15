package com.ledger.ledger_backend.transfer

import com.ledger.ledger_backend.common.InvalidTransferException
import org.springframework.http.HttpStatus
import org.springframework.http.ProblemDetail
import org.springframework.http.ResponseEntity

fun TransferResult.toHttpResponse(): ResponseEntity<Any> = when (this) {
    is TransferResult.Completed ->
        ResponseEntity.status(HttpStatus.CREATED).body(transfer)

    is TransferResult.Replayed ->
        ResponseEntity.ok().header(REPLAYED_HEADER, "true").body(transfer)

    is TransferResult.InsufficientFunds -> {
        val problem = ProblemDetail.forStatusAndDetail(
            HttpStatus.UNPROCESSABLE_ENTITY,
            "Insufficient funds",
        ).apply {
            title = "Insufficient funds"
            setProperty("shortfall", shortfall.toPlainString())
            setProperty("transferId", transfer.id)
        }
        ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY).body(problem)
    }
}

private const val REPLAYED_HEADER = "Idempotent-Replayed"
private const val MAX_KEY_LENGTH = 64

fun normalizeIdempotencyKey(raw: String?): String? {
    if (raw == null) return null
    val key = raw.trim()
    if (key.isEmpty() || key.length > MAX_KEY_LENGTH) {
        throw InvalidTransferException("Idempotency-Key must be 1 to $MAX_KEY_LENGTH characters")
    }
    return key
}