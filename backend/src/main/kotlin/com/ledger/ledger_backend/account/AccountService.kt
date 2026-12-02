package com.ledger.ledger_backend.account

import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import com.ledger.ledger_backend.common.UnsupportedCurrencyException

@Service
class AccountService(
    private val accountRepository: AccountRepository,
) {

    @Transactional
    fun create(request: CreateAccountRequest): AccountResponse {
        if (!accountRepository.existsByAccountTypeAndCurrency(AccountType.SYSTEM, request.currency)) {
            throw UnsupportedCurrencyException(request.currency)
        }

        val account = accountRepository.save(
            Account(
                ownerName = request.ownerName.trim(),
                currency = request.currency,
            )
        )
        return account.toResponse()
    }

    @Transactional(readOnly = true)
    fun get(id: Long): AccountResponse =
        accountRepository.findById(id)
            .orElseThrow { AccountNotFoundException(id) }
            .toResponse()
}