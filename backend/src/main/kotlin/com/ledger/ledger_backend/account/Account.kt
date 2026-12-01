package com.ledger.ledger_backend.account

import jakarta.persistence.*
import java.math.BigDecimal
import java.time.Instant

enum class AccountType { USER, SYSTEM }

@Entity
@Table(name = "accounts")
class Account(
    @Column(name = "owner_name", nullable = false, length = 100)
    var ownerName: String,

    @Column(nullable = false, length = 3)
    val currency: String,

    @Enumerated(EnumType.STRING)
    @Column(name = "account_type", nullable = false, length = 10)
    val accountType: AccountType = AccountType.USER,

    @Column(nullable = false, precision = 19, scale = 4)
    var balance: BigDecimal = BigDecimal.ZERO,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long? = null

    @Version
    var version: Long = 0

    @Column(name = "created_at", nullable = false, updatable = false)
    val createdAt: Instant = Instant.now()

    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant = Instant.now()
}