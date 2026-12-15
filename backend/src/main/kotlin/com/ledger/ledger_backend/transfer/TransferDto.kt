package com.ledger.ledger_backend.transfer

import jakarta.validation.constraints.Digits
import jakarta.validation.constraints.Positive
import java.math.BigDecimal
import java.time.Instant
import com.fasterxml.jackson.annotation.JsonFormat

data class AmountRequest(
    @field:Positive
    @field:Digits(integer = 15, fraction = 4)
    val amount: BigDecimal,
)

data class TransferResponse(
    val id: Long,
    val fromAccountId: Long,
    val toAccountId: Long,
    @get:JsonFormat(shape = JsonFormat.Shape.STRING)
    val amount: BigDecimal,
    val currency: String,
    val status: TransferStatus,
    val failureReason: String?,
    val createdAt: Instant,
)

data class TransferRequest(
    val fromAccountId: Long,
    val toAccountId: Long,
    @field:Positive
    @field:Digits(integer = 15, fraction = 4)
    val amount: BigDecimal,
)

fun Transfer.toResponse() = TransferResponse(
    id = requireNotNull(id) { "Transfer must be persisted before mapping" },
    fromAccountId = fromAccountId,
    toAccountId = toAccountId,
    amount = amount,
    currency = currency,
    status = status,
    failureReason = failureReason,
    createdAt = createdAt,
)

// Expected business outcomes are represented as types, not as exceptions.
sealed interface TransferResult {
    data class Completed(val transfer: TransferResponse) : TransferResult
    data class InsufficientFunds(
        val transfer: TransferResponse,
        val shortfall: BigDecimal,
    ) : TransferResult
    data class Replayed(val transfer: TransferResponse) : TransferResult
}