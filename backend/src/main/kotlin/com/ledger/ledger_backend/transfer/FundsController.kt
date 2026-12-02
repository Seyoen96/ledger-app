package com.ledger.ledger_backend.transfer

import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.ProblemDetail
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/accounts/{accountId}")
class FundsController(
    private val transferService: TransferService,
) {

    @PostMapping("/deposits")
    fun deposit(
        @PathVariable accountId: Long,
        @Valid @RequestBody request: AmountRequest,
    ): ResponseEntity<Any> = respond(transferService.deposit(accountId, request.amount))

    @PostMapping("/withdrawals")
    fun withdraw(
        @PathVariable accountId: Long,
        @Valid @RequestBody request: AmountRequest,
    ): ResponseEntity<Any> = respond(transferService.withdraw(accountId, request.amount))

    private fun respond(result: TransferResult): ResponseEntity<Any> = when (result) {
        is TransferResult.Completed ->
            ResponseEntity.status(HttpStatus.CREATED).body(result.transfer)

        is TransferResult.InsufficientFunds -> {
            val problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.UNPROCESSABLE_ENTITY,
                "Insufficient funds",
            ).apply {
                title = "Insufficient funds"
                setProperty("shortfall", result.shortfall)
                setProperty("transferId", result.transfer.id)
            }
            ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY).body(problem)
        }
    }
}