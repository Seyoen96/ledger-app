package com.ledger.ledger_backend.transfer

import jakarta.persistence.*
import java.math.BigDecimal
import java.time.Instant

enum class TransferStatus { PENDING, COMPLETED, FAILED }

@Entity
@Table(name = "transfers")
class Transfer(
    @Column(name = "idempotency_key", length = 64)
    val idempotencyKey: String?,

    @Column(name = "from_account_id", nullable = false)
    val fromAccountId: Long,

    @Column(name = "to_account_id", nullable = false)
    val toAccountId: Long,

    @Column(nullable = false, precision = 19, scale = 4)
    val amount: BigDecimal,

    @Column(nullable = false, length = 3)
    val currency: String,

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    var status: TransferStatus = TransferStatus.PENDING,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long? = null

    @Column(name = "failure_reason", length = 255)
    var failureReason: String? = null

    @Column(name = "created_at", nullable = false, updatable = false)
    val createdAt: Instant = Instant.now()

    @Column(name = "completed_at")
    var completedAt: Instant? = null
}