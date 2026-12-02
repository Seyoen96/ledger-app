package com.ledger.ledger_backend.account

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.math.BigDecimal

class AccountTest {

    private fun account(balance: String, type: AccountType = AccountType.USER) =
        Account(ownerName = "Alice", currency = "NOK", accountType = type, balance = BigDecimal(balance))

    @Test
    fun `credit increases the balance`() {
        val account = account("100.00")
        account.credit(BigDecimal("25.50"))
        assertEquals(0, BigDecimal("125.50").compareTo(account.balance))
    }

    @Test
    fun `debit decreases the balance`() {
        val account = account("100.00")
        account.debit(BigDecimal("30.00"))
        assertEquals(0, BigDecimal("70.00").compareTo(account.balance))
    }

    @Test
    fun `user account cannot be debited beyond its balance`() {
        val account = account("10.00")
        assertFalse(account.hasSufficientFunds(BigDecimal("10.01")))
        assertThrows<IllegalStateException> { account.debit(BigDecimal("10.01")) }
    }

    @Test
    fun `system account may go negative`() {
        val account = account("0.00", AccountType.SYSTEM)
        assertTrue(account.hasSufficientFunds(BigDecimal("500.00")))
        account.debit(BigDecimal("500.00"))
        assertEquals(0, BigDecimal("-500.00").compareTo(account.balance))
    }

    @Test
    fun `non-positive amounts are rejected`() {
        val account = account("100.00")
        assertThrows<IllegalArgumentException> { account.credit(BigDecimal.ZERO) }
        assertThrows<IllegalArgumentException> { account.debit(BigDecimal("-1")) }
    }
}