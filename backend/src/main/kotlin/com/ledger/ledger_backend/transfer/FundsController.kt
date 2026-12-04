package com.ledger.ledger_backend.transfer

import jakarta.validation.Valid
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
    ): ResponseEntity<Any> = transferService.deposit(accountId, request.amount).toHttpResponse()

    @PostMapping("/withdrawals")
    fun withdraw(
        @PathVariable accountId: Long,
        @Valid @RequestBody request: AmountRequest,
    ): ResponseEntity<Any> = transferService.withdraw(accountId, request.amount).toHttpResponse()
}