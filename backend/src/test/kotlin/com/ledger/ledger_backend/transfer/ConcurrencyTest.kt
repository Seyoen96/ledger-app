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
class ConcurrencyTest @Autowired constructor(
    private val accountRepository: AccountRepository,
    private val ledgerEntryRepository: LedgerEntryRepository,
    private val transferService: TransferService,
) {

    private data class Tally(
        val completed: Int,
        val insufficient: Int,
        val conflicts: Int,
        val lockFailures: Int,
        val other: List<Throwable>,
        val elapsedMs: Long,
    ) {
        override fun toString() =
            "completed=$completed, insufficient=$insufficient, conflicts=$conflicts, " +
                    "lockFailures=$lockFailures, other=${other.map { it::class.simpleName }}, " +
                    "elapsed=${elapsedMs}ms"
    }

    // Releases all tasks at the same instant and classifies the outcomes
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
            val startedAt = System.nanoTime()
            start.countDown()
            val results = futures.map { it.get(60, TimeUnit.SECONDS) }
            val elapsedMs = (System.nanoTime() - startedAt) / 1_000_000
            val errors = results.mapNotNull { it.second }
            return Tally(
                completed = results.count { it.first is TransferResult.Completed },
                insufficient = results.count { it.first is TransferResult.InsufficientFunds },
                conflicts = errors.count { it is OptimisticLockingFailureException },
                lockFailures = errors.count { it is PessimisticLockingFailureException },
                other = errors.filter {
                    it !is OptimisticLockingFailureException && it !is PessimisticLockingFailureException
                },
                elapsedMs = elapsedMs,
            )
        } finally {
            pool.shutdownNow()
        }
    }

    private fun newAccount(): Long =
        requireNotNull(accountRepository.save(Account(ownerName = "Test", currency = "NOK")).id)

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

    // Money is only ever moved between accounts of one currency, so the total must stay zero
    private fun assertZeroSum() =
        assertAmount("0", accountRepository.sumBalanceByCurrency("NOK") ?: BigDecimal.ZERO)

    private fun assertNoFailures(tally: Tally) {
        assertTrue(tally.other.isEmpty(), "unexpected errors: ${tally.other}")
        assertEquals(0, tally.conflicts, "optimistic conflicts: $tally")
        assertEquals(0, tally.lockFailures, "lock failures or deadlocks: $tally")
    }

    @Test
    fun `S1 simultaneous transfers from one account all succeed`() {
        val a = newAccount()
        val b = newAccount()
        transferService.deposit(a, BigDecimal("1000.00"))
        val amount = BigDecimal("10.00")
        val tasks: List<() -> TransferResult> =
            List(8) { { transferService.transfer(a, b, amount) } }

        val tally = runConcurrently(tasks)
        println("S1 same-source transfers: $tally")

        assertNoFailures(tally)
        assertEquals(8, tally.completed)
        assertAmount("920.00", balanceOf(a))
        assertAmount("80.00", balanceOf(b))
        assertLedgerMatchesBalance(a)
        assertLedgerMatchesBalance(b)
        assertZeroSum()
    }

    @Test
    fun `S2 opposite transfers between two accounts do not deadlock`() {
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

        assertNoFailures(tally)
        assertEquals(8, tally.completed)
        assertAmount("500.00", balanceOf(a))
        assertAmount("500.00", balanceOf(b))
        assertLedgerMatchesBalance(a)
        assertLedgerMatchesBalance(b)
        assertZeroSum()
    }

    @Test
    fun `S3 simultaneous deposits into different accounts all succeed`() {
        val accounts = List(8) { newAccount() }
        val amount = BigDecimal("10.00")
        val tasks: List<() -> TransferResult> =
            accounts.map { id -> { transferService.deposit(id, amount) } }

        val tally = runConcurrently(tasks)
        println("S3 deposits via the shared system account: $tally")

        assertNoFailures(tally)
        assertEquals(8, tally.completed)
        accounts.forEach {
            assertAmount("10.00", balanceOf(it))
            assertLedgerMatchesBalance(it)
        }
        assertZeroSum()
    }

    @Test
    fun `S4 a race for the last funds never overdraws the account`() {
        val a = newAccount()
        val b = newAccount()
        transferService.deposit(a, BigDecimal("40.00"))
        val amount = BigDecimal("10.00")
        val tasks: List<() -> TransferResult> =
            List(9) { { transferService.transfer(a, b, amount) } }

        val tally = runConcurrently(tasks)
        println("S4 race for the last funds: $tally")

        assertNoFailures(tally)
        assertEquals(4, tally.completed)
        assertEquals(5, tally.insufficient)
        assertAmount("0.00", balanceOf(a))
        assertAmount("40.00", balanceOf(b))
        assertLedgerMatchesBalance(a)
        assertLedgerMatchesBalance(b)
        assertZeroSum()
    }

    @Test
    fun `S5 a ring of transfers across three accounts does not deadlock`() {
        val a = newAccount()
        val b = newAccount()
        val c = newAccount()
        listOf(a, b, c).forEach { transferService.deposit(it, BigDecimal("100.00")) }
        val amount = BigDecimal("10.00")
        val tasks: List<() -> TransferResult> =
            List(3) { { transferService.transfer(a, b, amount) } } +
                    List(3) { { transferService.transfer(b, c, amount) } } +
                    List(3) { { transferService.transfer(c, a, amount) } }

        val tally = runConcurrently(tasks)
        println("S5 ring transfers: $tally")

        assertNoFailures(tally)
        assertEquals(9, tally.completed)
        listOf(a, b, c).forEach {
            assertAmount("100.00", balanceOf(it))
            assertLedgerMatchesBalance(it)
        }
        assertZeroSum()
    }
}