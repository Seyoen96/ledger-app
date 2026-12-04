package com.ledger.ledger_backend.ledger

import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository

interface LedgerEntryRepository : JpaRepository<LedgerEntry, Long> {
    fun findByAccountId(accountId: Long, pageable: Pageable): Page<LedgerEntry>
    fun findByTransferId(transferId: Long): List<LedgerEntry>
}