package com.ledger.ledger_backend.account

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size
import java.math.BigDecimal
import java.time.Instant
import com.fasterxml.jackson.annotation.JsonFormat

data class CreateAccountRequest(
    @field:NotBlank
    @field:Size(max = 100)
    val ownerName: String,

    @field:Pattern(regexp = "^[A-Z]{3}$", message = "must be a 3-letter uppercase currency code")
    val currency: String,
)

data class AccountResponse(
    val id: Long,
    val ownerName: String,
    val currency: String,
    @get:JsonFormat(shape = JsonFormat.Shape.STRING)
    val balance: BigDecimal,
    val createdAt: Instant,
)

fun Account.toResponse() = AccountResponse(
    id = requireNotNull(id) { "Account must be persisted before mapping" },
    ownerName = ownerName,
    currency = currency,
    balance = balance,
    createdAt = createdAt,
)