package com.ledger.ledger_backend.ledger

import jakarta.persistence.*
import java.math.BigDecimal
import java.time.Instant

enum class EntryDirection { DEBIT, CREDIT }

@Entity
@Table(name = "ledger_entries")
class LedgerEntry(
    @Column(name = "transfer_id", nullable = false)
    val transferId: Long,

    @Column(name = "account_id", nullable = false)
    val accountId: Long,

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 6)
    val direction: EntryDirection,

    @Column(nullable = false, precision = 19, scale = 4)
    val amount: BigDecimal,

    @Column(name = "balance_after", nullable = false, precision = 19, scale = 4)
    val balanceAfter: BigDecimal,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long? = null

    @Column(name = "created_at", nullable = false, updatable = false)
    val createdAt: Instant = Instant.now()
}