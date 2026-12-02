package com.ledger.ledger_backend.account

import org.springframework.data.jpa.repository.JpaRepository

interface AccountRepository : JpaRepository<Account, Long> {
    fun findByAccountTypeAndCurrency(accountType: AccountType, currency: String): Account?
    fun existsByAccountTypeAndCurrency(accountType: AccountType, currency: String): Boolean
}