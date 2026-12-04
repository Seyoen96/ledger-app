package com.ledger.ledger_backend.transfer

import org.springframework.http.HttpStatus
import org.springframework.http.ProblemDetail
import org.springframework.http.ResponseEntity

fun TransferResult.toHttpResponse(): ResponseEntity<Any> = when (this) {
    is TransferResult.Completed ->
        ResponseEntity.status(HttpStatus.CREATED).body(transfer)

    is TransferResult.InsufficientFunds -> {
        val problem = ProblemDetail.forStatusAndDetail(
            HttpStatus.UNPROCESSABLE_ENTITY,
            "Insufficient funds",
        ).apply {
            title = "Insufficient funds"
            setProperty("shortfall", shortfall)
            setProperty("transferId", transfer.id)
        }
        ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY).body(problem)
    }
}