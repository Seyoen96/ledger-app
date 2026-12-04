package com.ledger.ledger_backend.ledger

import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@RestController
class LedgerController(
    private val ledgerQueryService: LedgerQueryService,
) {

    @GetMapping("/api/accounts/{accountId}/entries")
    fun history(
        @PathVariable accountId: Long,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "20") size: Int,
    ): PageResponse<LedgerEntryResponse> = ledgerQueryService.history(accountId, page, size)
}