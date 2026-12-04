package com.ledger.ledger_backend.transfer

import com.ledger.ledger_backend.account.Account
import com.ledger.ledger_backend.account.AccountNotFoundException
import com.ledger.ledger_backend.account.AccountRepository
import com.ledger.ledger_backend.account.AccountType
import com.ledger.ledger_backend.common.CurrencyMismatchException
import com.ledger.ledger_backend.common.UnsupportedCurrencyException
import com.ledger.ledger_backend.ledger.EntryDirection
import com.ledger.ledger_backend.ledger.LedgerEntry
import com.ledger.ledger_backend.ledger.LedgerEntryRepository
import com.ledger.ledger_backend.common.InvalidTransferException
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.math.BigDecimal
import java.time.Instant

@Service
class TransferService(
    private val accountRepository: AccountRepository,
    private val transferRepository: TransferRepository,
    private val ledgerEntryRepository: LedgerEntryRepository,
) {

    @Transactional
    fun deposit(accountId: Long, amount: BigDecimal): TransferResult {
        val account = findAccount(accountId)
        val system = systemAccountFor(account.currency)
        return execute(from = system, to = account, amount = amount)
    }

    @Transactional
    fun withdraw(accountId: Long, amount: BigDecimal): TransferResult {
        val account = findAccount(accountId)
        val system = systemAccountFor(account.currency)
        return execute(from = account, to = system, amount = amount)
    }

    @Transactional
    fun transfer(fromAccountId: Long, toAccountId: Long, amount: BigDecimal): TransferResult {
        if (fromAccountId == toAccountId) {
            throw InvalidTransferException("Source and destination accounts must differ")
        }
        val from = findAccount(fromAccountId)
        val to = findAccount(toAccountId)
        if (from.accountType != AccountType.USER || to.accountType != AccountType.USER) {
            throw InvalidTransferException("System accounts cannot be used in user transfers")
        }
        return execute(from, to, amount)
    }

    private fun execute(from: Account, to: Account, amount: BigDecimal): TransferResult {
        if (from.currency != to.currency) {
            throw CurrencyMismatchException(from.currency, to.currency)
        }
        val fromId = requireNotNull(from.id)
        val toId = requireNotNull(to.id)

        if (!from.hasSufficientFunds(amount)) {
            val failed = Transfer(
                idempotencyKey = null,
                fromAccountId = fromId,
                toAccountId = toId,
                amount = amount,
                currency = from.currency,
                status = TransferStatus.FAILED,
            ).apply { failureReason = "INSUFFICIENT_FUNDS" }
            val saved = transferRepository.save(failed)
            return TransferResult.InsufficientFunds(
                transfer = saved.toResponse(),
                shortfall = amount - from.balance,
            )
        }

        val transfer = transferRepository.save(
            Transfer(
                idempotencyKey = null,
                fromAccountId = fromId,
                toAccountId = toId,
                amount = amount,
                currency = from.currency,
                status = TransferStatus.COMPLETED,
            ).apply { completedAt = Instant.now() }
        )
        val transferId = requireNotNull(transfer.id)

        from.debit(amount)
        to.credit(amount)

        ledgerEntryRepository.saveAll(
            listOf(
                LedgerEntry(transferId, fromId, EntryDirection.DEBIT, amount, from.balance),
                LedgerEntry(transferId, toId, EntryDirection.CREDIT, amount, to.balance),
            )
        )
        return TransferResult.Completed(transfer.toResponse())
    }

    private fun findAccount(id: Long): Account =
        accountRepository.findById(id).orElseThrow { AccountNotFoundException(id) }

    private fun systemAccountFor(currency: String): Account =
        accountRepository.findByAccountTypeAndCurrency(AccountType.SYSTEM, currency)
            ?: throw UnsupportedCurrencyException(currency)
}