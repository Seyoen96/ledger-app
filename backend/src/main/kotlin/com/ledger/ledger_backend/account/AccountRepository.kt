package com.ledger.ledger_backend.account

import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.math.BigDecimal

interface AccountRepository : JpaRepository<Account, Long> {

    fun findByAccountTypeAndCurrency(accountType: AccountType, currency: String): Account?

    fun existsByAccountTypeAndCurrency(accountType: AccountType, currency: String): Boolean

    /** Row lock: other transactions wanting this account wait until we commit or roll back. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Account a where a.id = :id")
    fun findByIdForUpdate(@Param("id") id: Long): Account?

    // Scalar queries do not load the entity into the persistence context, so the
    // later locking read cannot return a stale, already-cached instance.
    @Query("select a.currency from Account a where a.id = :id")
    fun findCurrencyById(@Param("id") id: Long): String?

    @Query("select a.id from Account a where a.accountType = :type and a.currency = :currency")
    fun findIdByTypeAndCurrency(
        @Param("type") type: AccountType,
        @Param("currency") currency: String,
    ): Long?

    @Query("select sum(a.balance) from Account a where a.currency = :currency")
    fun sumBalanceByCurrency(@Param("currency") currency: String): BigDecimal?
}