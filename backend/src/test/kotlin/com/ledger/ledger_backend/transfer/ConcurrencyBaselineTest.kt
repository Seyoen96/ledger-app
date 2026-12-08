package com.ledger.ledger_backend.transfer

import com.ledger.ledger_backend.TestcontainersConfiguration
import com.ledger.ledger_backend.account.Account
import com.ledger.ledger_backend.account.AccountRepository
import com.ledger.ledger_backend.ledger.EntryDirection
import com.ledger.ledger_backend.ledger.LedgerEntryRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.dao.OptimisticLockingFailureException
import org.springframework.dao.PessimisticLockingFailureException
import org.springframework.data.domain.Pageable
import java.math.BigDecimal
import java.util.concurrent.Callable
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

@SpringBootTest
@Import(TestcontainersConfiguration::class)
class ConcurrencyBaselineTest @Autowired constructor(
    private val accountRepository: AccountRepository,
    private val ledgerEntryRepository: LedgerEntryRepository,
    private val transferService: TransferService,
) {

    private data class Tally(
        val completed: Int,
        val insufficient: Int,
        val conflicts: Int,
        val deadlocks: Int,
        val other: List<Throwable>,
    ) {
        override fun toString() =
            "completed=$completed, insufficient=$insufficient, conflicts=$conflicts, " +
                    "deadlocks=$deadlocks, other=${other.map { it::class.simpleName }}"
    }

    // Once all tasks are prepared, launch them simultaneously and then categorize the results.
    private fun runConcurrently(tasks: List<() -> TransferResult>): Tally {
        val pool = Executors.newFixedThreadPool(tasks.size)
        try {
            val ready = CountDownLatch(tasks.size)
            val start = CountDownLatch(1)
            val futures = tasks.map { task ->
                pool.submit(Callable<Pair<TransferResult?, Throwable?>> {
                    ready.countDown()
                    start.await()
                    try {
                        Pair(task(), null)
                    } catch (e: Throwable) {
                        Pair(null, e)
                    }
                })
            }
            ready.await()
            start.countDown()
            val results = futures.map { it.get(60, TimeUnit.SECONDS) }
            val errors = results.mapNotNull { it.second }
            return Tally(
                completed = results.count { it.first is TransferResult.Completed },
                insufficient = results.count { it.first is TransferResult.InsufficientFunds },
                conflicts = errors.count { it is OptimisticLockingFailureException },
                deadlocks = errors.count { it is PessimisticLockingFailureException },
                other = errors.filter {
                    it !is OptimisticLockingFailureException && it !is PessimisticLockingFailureException
                },
            )
        } finally {
            pool.shutdownNow()
        }
    }

    private fun newAccount(): Long =
        requireNotNull(accountRepository.save(Account(ownerName = "Test", currency = "NOK")).id)

    private fun balanceOf(id: Long): BigDecimal =
        accountRepository.findById(id).orElseThrow().balance

    private fun assertAmount(expected: BigDecimal, actual: BigDecimal) =
        assertEquals(0, expected.compareTo(actual), "expected $expected but was $actual")

    private fun assertLedgerMatchesBalance(accountId: Long) {
        val entries = ledgerEntryRepository.findByAccountId(accountId, Pageable.unpaged()).content
        val net = entries.fold(BigDecimal.ZERO) { sum, e ->
            if (e.direction == EntryDirection.CREDIT) sum + e.amount else sum - e.amount
        }
        assertAmount(net, balanceOf(accountId))
    }

    @Test
    fun `S1 concurrent transfers from one account conserve money`() {
        val a = newAccount()
        val b = newAccount()
        transferService.deposit(a, BigDecimal("1000.00"))
        val amount = BigDecimal("10.00")
        val tasks: List<() -> TransferResult> =
            List(8) { { transferService.transfer(a, b, amount) } }

        val tally = runConcurrently(tasks)
        println("S1 same-source transfers: $tally")

        assertTrue(tally.other.isEmpty(), "unexpected errors: ${tally.other}")
        val moved = amount * BigDecimal(tally.completed)
        assertAmount(BigDecimal("1000.00") - moved, balanceOf(a))
        assertAmount(moved, balanceOf(b))
        assertLedgerMatchesBalance(a)
        assertLedgerMatchesBalance(b)
    }

    @Test
    fun `S2 opposite transfers between two accounts conserve money`() {
        val a = newAccount()
        val b = newAccount()
        transferService.deposit(a, BigDecimal("500.00"))
        transferService.deposit(b, BigDecimal("500.00"))
        val amount = BigDecimal("10.00")
        val tasks: List<() -> TransferResult> =
            List(4) { { transferService.transfer(a, b, amount) } } +
                    List(4) { { transferService.transfer(b, a, amount) } }

        val tally = runConcurrently(tasks)
        println("S2 opposite transfers: $tally")

        assertTrue(tally.other.isEmpty(), "unexpected errors: ${tally.other}")
        assertAmount(BigDecimal("1000.00"), balanceOf(a) + balanceOf(b))
        assertLedgerMatchesBalance(a)
        assertLedgerMatchesBalance(b)
    }

    @Test
    fun `S3 concurrent deposits into different accounts share the system account`() {
        val accounts = List(8) { newAccount() }
        val amount = BigDecimal("10.00")
        val tasks: List<() -> TransferResult> =
            accounts.map { id -> { transferService.deposit(id, amount) } }

        val tally = runConcurrently(tasks)
        println("S3 deposits via the shared system account: $tally")

        assertTrue(tally.other.isEmpty(), "unexpected errors: ${tally.other}")
        val total = accounts.fold(BigDecimal.ZERO) { sum, id -> sum + balanceOf(id) }
        assertAmount(amount * BigDecimal(tally.completed), total)
        accounts.forEach { assertLedgerMatchesBalance(it) }
    }
}