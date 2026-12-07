package com.ledger.ledger_backend.transfer

import org.springframework.data.jpa.repository.JpaRepository

interface TransferRepository : JpaRepository<Transfer, Long> {
    fun findByIdempotencyKey(idempotencyKey: String): Transfer?
    fun existsByIdempotencyKey(idempotencyKey: String): Boolean
}