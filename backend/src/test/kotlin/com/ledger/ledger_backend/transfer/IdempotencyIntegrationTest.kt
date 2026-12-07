package com.ledger.ledger_backend.transfer

import com.ledger.ledger_backend.TestcontainersConfiguration
import com.ledger.ledger_backend.account.Account
import com.ledger.ledger_backend.account.AccountRepository
import com.ledger.ledger_backend.common.IdempotencyKeyReuseException
import com.ledger.ledger_backend.ledger.LedgerEntryRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.fail
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import java.math.BigDecimal
import java.util.UUID
import java.util.concurrent.Callable
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

@SpringBootTest
@Import(TestcontainersConfiguration::class)
class IdempotencyIntegrationTest @Autowired constructor(
    private val accountRepository: AccountRepository,
    private val ledgerEntryRepository: LedgerEntryRepository,
    private val transferRepository: TransferRepository,
    private val transferService: TransferService,
    private val idempotentExecutor: IdempotentExecutor,
) {

    private fun newAccount(): Long =
        requireNotNull(accountRepository.save(Account(ownerName = "Test", currency = "NOK")).id)

    private fun balanceOf(id: Long): BigDecimal =
        accountRepository.findById(id).orElseThrow().balance

    private fun assertAmount(expected: String, actual: BigDecimal) =
        assertEquals(0, BigDecimal(expected).compareTo(actual), "expected $expected but was $actual")

    private fun newKey(): String = UUID.randomUUID().toString()

    @Test
    fun `repeating a request with the same key moves money once and replays the result`() {
        val a = newAccount()
        val b = newAccount()
        transferService.deposit(a, BigDecimal("100.00"))
        val key = newKey()

        val first = transferService.transfer(a, b, BigDecimal("30.00"), key)
        val second = transferService.transfer(a, b, BigDecimal("30.00"), key)

        val completed = first as? TransferResult.Completed ?: fail("expected Completed but was $first")
        val replayed = second as? TransferResult.Replayed ?: fail("expected Replayed but was $second")
        assertEquals(completed.transfer.id, replayed.transfer.id)
        assertAmount("70.00", balanceOf(a))
        assertAmount("30.00", balanceOf(b))
        assertEquals(2, ledgerEntryRepository.findByTransferId(completed.transfer.id).size)
    }

    @Test
    fun `reusing a key with different parameters is rejected`() {
        val a = newAccount()
        val b = newAccount()
        transferService.deposit(a, BigDecimal("100.00"))
        val key = newKey()
        transferService.transfer(a, b, BigDecimal("30.00"), key)

        assertThrows<IdempotencyKeyReuseException> {
            transferService.transfer(a, b, BigDecimal("31.00"), key)
        }
        assertAmount("70.00", balanceOf(a))
    }

    @Test
    fun `requests without a key are not deduplicated`() {
        val a = newAccount()
        val b = newAccount()
        transferService.deposit(a, BigDecimal("100.00"))

        transferService.transfer(a, b, BigDecimal("10.00"))
        transferService.transfer(a, b, BigDecimal("10.00"))

        assertAmount("80.00", balanceOf(a))
        assertAmount("20.00", balanceOf(b))
    }

    @Test
    fun `a failed attempt does not consume the key`() {
        val a = newAccount()
        val b = newAccount()
        transferService.deposit(a, BigDecimal("10.00"))
        val key = newKey()

        val failed = transferService.transfer(a, b, BigDecimal("20.00"), key)
        assertEquals(true, failed is TransferResult.InsufficientFunds)

        transferService.deposit(a, BigDecimal("50.00"))
        val retried = transferService.transfer(a, b, BigDecimal("20.00"), key)

        assertEquals(true, retried is TransferResult.Completed)
        assertAmount("40.00", balanceOf(a))
        assertAmount("20.00", balanceOf(b))
        assertEquals(1, transferRepository.findAll().count { it.idempotencyKey == key })
    }

    @Test
    fun `concurrent requests with the same key move money exactly once`() {
        val a = newAccount()
        val b = newAccount()
        transferService.deposit(a, BigDecimal("100.00"))
        val key = newKey()
        val threads = 8

        val pool = Executors.newFixedThreadPool(threads)
        try {
            val ready = CountDownLatch(threads)
            val start = CountDownLatch(1)
            val futures = (1..threads).map {
                pool.submit(Callable<TransferResult> {
                    ready.countDown()
                    start.await()
                    idempotentExecutor.run(key) {
                        transferService.transfer(a, b, BigDecimal("10.00"), key)
                    }
                })
            }
            ready.await()
            start.countDown()
            val results = futures.map { it.get(30, TimeUnit.SECONDS) }

            assertEquals(1, results.count { it is TransferResult.Completed })
            assertEquals(threads - 1, results.count { it is TransferResult.Replayed })
            assertAmount("90.00", balanceOf(a))
            assertAmount("10.00", balanceOf(b))
            assertEquals(1, transferRepository.findAll().count { it.idempotencyKey == key })
        } finally {
            pool.shutdownNow()
        }
    }
}