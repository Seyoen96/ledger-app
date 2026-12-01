package com.ledger.ledger_backend.account

class AccountNotFoundException(val accountId: Long) :
    RuntimeException("Account not found: $accountId")