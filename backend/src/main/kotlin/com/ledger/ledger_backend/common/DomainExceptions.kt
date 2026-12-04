package com.ledger.ledger_backend.common

class UnsupportedCurrencyException(val currency: String) :
    RuntimeException("Unsupported currency: $currency")

class CurrencyMismatchException(val from: String, val to: String) :
    RuntimeException("Currency mismatch: $from vs $to")

class InvalidTransferException(message: String) : RuntimeException(message)