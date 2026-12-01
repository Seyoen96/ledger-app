package com.ledger.ledger_backend.account

import jakarta.validation.Valid
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*
import java.net.URI

@RestController
@RequestMapping("/api/accounts")
class AccountController(
    private val accountService: AccountService,
) {

    @PostMapping
    fun create(@Valid @RequestBody request: CreateAccountRequest): ResponseEntity<AccountResponse> {
        val created = accountService.create(request)
        return ResponseEntity
            .created(URI.create("/api/accounts/${created.id}"))
            .body(created)
    }

    @GetMapping("/{id}")
    fun get(@PathVariable id: Long): AccountResponse = accountService.get(id)
}