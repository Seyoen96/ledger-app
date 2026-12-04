package com.ledger.ledger_backend.transfer

import com.ledger.ledger_backend.TestcontainersConfiguration
import com.ledger.ledger_backend.account.Account
import com.ledger.ledger_backend.account.AccountRepository
import com.ledger.ledger_backend.account.AccountType
import com.ledger.ledger_backend.common.CurrencyMismatchException
import com.ledger.ledger_backend.common.InvalidTransferException
import com.ledger.ledger_backend.ledger.EntryDirection
import com.ledger.ledger_backend.ledger.LedgerEntryRepository
import com.ledger.ledger_backend.ledger.LedgerQueryService
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assertions.fail
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.data.domain.Pageable
import java.math.BigDecimal

@SpringBootTest
@Import(TestcontainersConfiguration::class)
class LedgerIntegrationTest @Autowired constructor(
    private val accountRepository: AccountRepository,
    private val ledgerEntryRepository: LedgerEntryRepository,
    private val transferService: TransferService,
    private val ledgerQueryService: LedgerQueryService,
) {

    private fun newAccount(currency: String = "NOK"): Long =
        requireNotNull(accountRepository.save(Account(ownerName = "Test", currency = currency)).id)

    private fun balanceOf(id: Long): BigDecimal =
        accountRepository.findById(id).orElseThrow().balance

    private fun assertAmount(expected: String, actual: BigDecimal) =
        assertEquals(0, BigDecimal(expected).compareTo(actual), "expected $expected but was $actual")

    private fun assertLedgerMatchesBalance(accountId: Long) {
        val entries = ledgerEntryRepository.findByAccountId(accountId, Pageable.unpaged()).content
        val net = entries.fold(BigDecimal.ZERO) { sum, e ->
            if (e.direction == EntryDirection.CREDIT) sum + e.amount else sum - e.amount
        }
        assertEquals(0, balanceOf(accountId).compareTo(net), "ledger sum $net does not match balance")
    }

    @Test
    fun `transfer moves money and writes two balanced ledger entries`() {
        val a = newAccount()
        val b = newAccount()
        transferService.deposit(a, BigDecimal("200.00"))

        val result = transferService.transfer(a, b, BigDecimal("50.00"))

        val completed = result as? TransferResult.Completed ?: fail("expected Completed but was $result")
        assertAmount("150.00", balanceOf(a))
        assertAmount("50.00", balanceOf(b))

        val entries = ledgerEntryRepository.findByTransferId(completed.transfer.id)
        assertEquals(2, entries.size)
        val debit = entries.single { it.direction == EntryDirection.DEBIT }
        val credit = entries.single { it.direction == EntryDirection.CREDIT }
        assertEquals(a, debit.accountId)
        assertEquals(b, credit.accountId)
        assertAmount("50.00", debit.amount)
        assertAmount("50.00", credit.amount)

        assertLedgerMatchesBalance(a)
        assertLedgerMatchesBalance(b)
    }

    @Test
    fun `insufficient funds is recorded as FAILED and changes nothing`() {
        val a = newAccount()
        val b = newAccount()
        transferService.deposit(a, BigDecimal("10.00"))

        val result = transferService.transfer(a, b, BigDecimal("10.01"))

        val insufficient = result as? TransferResult.InsufficientFunds
            ?: fail("expected InsufficientFunds but was $result")
        assertAmount("0.01", insufficient.shortfall)
        assertEquals(TransferStatus.FAILED, insufficient.transfer.status)
        assertAmount("10.00", balanceOf(a))
        assertAmount("0.00", balanceOf(b))
        assertTrue(ledgerEntryRepository.findByTransferId(insufficient.transfer.id).isEmpty())
    }

    @Test
    fun `withdraw reduces the balance and keeps the ledger consistent`() {
        val a = newAccount()
        transferService.deposit(a, BigDecimal("100.00"))

        transferService.withdraw(a, BigDecimal("30.00"))

        assertAmount("70.00", balanceOf(a))
        assertLedgerMatchesBalance(a)
    }

    @Test
    fun `transfer between different currencies is rejected`() {
        val nok = newAccount("NOK")
        val eur = newAccount("EUR")
        assertThrows<CurrencyMismatchException> {
            transferService.transfer(nok, eur, BigDecimal("1.00"))
        }
    }

    @Test
    fun `transfer to the same account is rejected`() {
        val a = newAccount()
        assertThrows<InvalidTransferException> {
            transferService.transfer(a, a, BigDecimal("1.00"))
        }
    }

    @Test
    fun `system accounts cannot take part in user transfers`() {
        val a = newAccount()
        val system = requireNotNull(
            accountRepository.findByAccountTypeAndCurrency(AccountType.SYSTEM, "NOK")?.id
        )
        assertThrows<InvalidTransferException> {
            transferService.transfer(a, system, BigDecimal("1.00"))
        }
    }

    @Test
    fun `history is paged and newest first`() {
        val a = newAccount()
        repeat(3) { transferService.deposit(a, BigDecimal("10.00")) }

        val first = ledgerQueryService.history(a, page = 0, size = 2)
        assertEquals(3L, first.totalElements)
        assertEquals(2, first.totalPages)
        assertEquals(2, first.items.size)
        assertAmount("30.00", first.items[0].balanceAfter)
        assertAmount("20.00", first.items[1].balanceAfter)

        val second = ledgerQueryService.history(a, page = 1, size = 2)
        assertEquals(1, second.items.size)
        assertAmount("10.00", second.items[0].balanceAfter)
    }
}