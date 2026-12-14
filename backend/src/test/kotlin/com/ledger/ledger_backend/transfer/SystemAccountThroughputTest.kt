package com.ledger.ledger_backend.transfer

import com.ledger.ledger_backend.TestcontainersConfiguration
import com.ledger.ledger_backend.account.Account
import com.ledger.ledger_backend.account.AccountRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import java.math.BigDecimal
import java.util.concurrent.Callable
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

@SpringBootTest
@Import(TestcontainersConfiguration::class)
class SystemAccountThroughputTest @Autowired constructor(
    private val accountRepository: AccountRepository,
    private val transferService: TransferService,
) {

    private fun newAccount(): Long =
        requireNotNull(accountRepository.save(Account(ownerName = "Test", currency = "NOK")).id)

    private fun assertAmount(expected: String, actual: BigDecimal) =
        assertEquals(0, BigDecimal(expected).compareTo(actual), "expected $expected but was $actual")

    @Test
    fun `deposits from unrelated users - throughput`() {
        val threads = 8
        val depositsPerThread = 25
        val accounts = List(threads) { newAccount() }

        val pool = Executors.newFixedThreadPool(threads)
        try {
            val ready = CountDownLatch(threads)
            val start = CountDownLatch(1)
            val futures = accounts.map { id ->
                pool.submit(Callable<Int> {
                    ready.countDown()
                    start.await()
                    var completed = 0
                    repeat(depositsPerThread) {
                        if (transferService.deposit(id, BigDecimal("1.00")) is TransferResult.Completed) {
                            completed++
                        }
                    }
                    completed
                })
            }
            ready.await()
            val startedAt = System.nanoTime()
            start.countDown()
            val completed = futures.map { it.get(120, TimeUnit.SECONDS) }.sum()
            val elapsedMs = (System.nanoTime() - startedAt) / 1_000_000
            val perSecond = completed * 1000.0 / elapsedMs
            println(
                "THROUGHPUT deposits: completed=$completed, elapsed=${elapsedMs}ms, " +
                        "perSecond=${"%.1f".format(perSecond)}"
            )

            assertEquals(threads * depositsPerThread, completed)
            accounts.forEach {
                assertAmount("$depositsPerThread.00", accountRepository.findById(it).orElseThrow().balance)
            }
            assertAmount("0", accountRepository.sumBalanceByCurrency("NOK") ?: BigDecimal.ZERO)
        } finally {
            pool.shutdownNow()
        }
    }
}