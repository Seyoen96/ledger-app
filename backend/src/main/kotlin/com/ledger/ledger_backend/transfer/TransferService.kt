package com.ledger.ledger_backend.transfer

import com.ledger.ledger_backend.account.Account
import com.ledger.ledger_backend.account.AccountNotFoundException
import com.ledger.ledger_backend.account.AccountRepository
import com.ledger.ledger_backend.account.AccountType
import com.ledger.ledger_backend.common.CurrencyMismatchException
import com.ledger.ledger_backend.common.IdempotencyKeyReuseException
import com.ledger.ledger_backend.common.InvalidTransferException
import com.ledger.ledger_backend.common.UnsupportedCurrencyException
import com.ledger.ledger_backend.ledger.EntryDirection
import com.ledger.ledger_backend.ledger.LedgerEntry
import com.ledger.ledger_backend.ledger.LedgerEntryRepository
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
    fun deposit(accountId: Long, amount: BigDecimal, idempotencyKey: String? = null): TransferResult {
        val (user, system) = lockUserAndSystem(accountId)
        return execute(from = system, to = user, amount = amount, idempotencyKey = idempotencyKey)
    }

    @Transactional
    fun withdraw(accountId: Long, amount: BigDecimal, idempotencyKey: String? = null): TransferResult {
        val (user, system) = lockUserAndSystem(accountId)
        return execute(from = user, to = system, amount = amount, idempotencyKey = idempotencyKey)
    }

    @Transactional
    fun transfer(
        fromAccountId: Long,
        toAccountId: Long,
        amount: BigDecimal,
        idempotencyKey: String? = null,
    ): TransferResult {
        if (fromAccountId == toAccountId) {
            throw InvalidTransferException("Source and destination accounts must differ")
        }
        val locked = lockInOrder(fromAccountId, toAccountId)
        val from = locked.getValue(fromAccountId)
        val to = locked.getValue(toAccountId)
        if (from.accountType != AccountType.USER || to.accountType != AccountType.USER) {
            throw InvalidTransferException("System accounts cannot be used in user transfers")
        }
        return execute(from, to, amount, idempotencyKey)
    }

    private fun execute(
        from: Account,
        to: Account,
        amount: BigDecimal,
        idempotencyKey: String?,
    ): TransferResult {
        val fromId = requireNotNull(from.id)
        val toId = requireNotNull(to.id)

        if (idempotencyKey != null) {
            val existing = transferRepository.findByIdempotencyKey(idempotencyKey)
            if (existing != null) {
                return replay(existing, fromId, toId, amount, idempotencyKey)
            }
        }

        if (from.currency != to.currency) {
            throw CurrencyMismatchException(from.currency, to.currency)
        }

        if (!from.hasSufficientFunds(amount)) {
            // A failed attempt stores no key: no money moved, so the same key may be retried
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
                idempotencyKey = idempotencyKey,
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

    private fun replay(
        existing: Transfer,
        fromId: Long,
        toId: Long,
        amount: BigDecimal,
        key: String,
    ): TransferResult {
        val sameRequest = existing.fromAccountId == fromId &&
                existing.toAccountId == toId &&
                existing.amount.compareTo(amount) == 0
        if (!sameRequest) {
            throw IdempotencyKeyReuseException(key)
        }
        return TransferResult.Replayed(existing.toResponse())
    }

    /**
     * Locks a user account together with one of the system accounts of its currency, in id order.
     * The system account is chosen deterministically from the user account id, so the load of all
     * deposits and withdrawals is spread over several rows instead of piling onto a single one.
     */
    private fun lockUserAndSystem(accountId: Long): Pair<Account, Account> {
        val currency = accountRepository.findCurrencyById(accountId)
            ?: throw AccountNotFoundException(accountId)
        val systemIds = accountRepository.findIdsByTypeAndCurrency(AccountType.SYSTEM, currency)
        if (systemIds.isEmpty()) {
            throw UnsupportedCurrencyException(currency)
        }
        if (accountId in systemIds) {
            throw InvalidTransferException("Deposits and withdrawals apply to user accounts only")
        }
        val systemId = systemIds[(accountId % systemIds.size).toInt()]
        val locked = lockInOrder(systemId, accountId)
        return locked.getValue(accountId) to locked.getValue(systemId)
    }

    /**
     * The one rule that prevents deadlocks: every transaction takes account locks in
     * ascending id order, so two transactions can never wait on each other in a cycle.
     */
    private fun lockInOrder(vararg ids: Long): Map<Long, Account> =
        ids.distinct().sorted().associateWith { id ->
            accountRepository.findByIdForUpdate(id) ?: throw AccountNotFoundException(id)
        }
}