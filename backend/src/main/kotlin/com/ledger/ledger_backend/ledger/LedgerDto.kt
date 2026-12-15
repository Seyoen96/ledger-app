package com.ledger.ledger_backend.ledger

import java.math.BigDecimal
import java.time.Instant
import com.fasterxml.jackson.annotation.JsonFormat

data class LedgerEntryResponse(
    val id: Long,
    val transferId: Long,
    val direction: EntryDirection,
    @get:JsonFormat(shape = JsonFormat.Shape.STRING)
    val amount: BigDecimal,
    @get:JsonFormat(shape = JsonFormat.Shape.STRING)
    val balanceAfter: BigDecimal,
    val createdAt: Instant,
)

data class PageResponse<T>(
    val items: List<T>,
    val page: Int,
    val size: Int,
    val totalElements: Long,
    val totalPages: Int,
)

fun LedgerEntry.toResponse() = LedgerEntryResponse(
    id = requireNotNull(id) { "LedgerEntry must be persisted before mapping" },
    transferId = transferId,
    direction = direction,
    amount = amount,
    balanceAfter = balanceAfter,
    createdAt = createdAt,
)