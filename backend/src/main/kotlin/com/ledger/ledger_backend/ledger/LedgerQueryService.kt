package com.ledger.ledger_backend.ledger

import com.ledger.ledger_backend.account.AccountNotFoundException
import com.ledger.ledger_backend.account.AccountRepository
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class LedgerQueryService(
    private val accountRepository: AccountRepository,
    private val ledgerEntryRepository: LedgerEntryRepository,
) {

    @Transactional(readOnly = true)
    fun history(accountId: Long, page: Int, size: Int): PageResponse<LedgerEntryResponse> {
        if (!accountRepository.existsById(accountId)) {
            throw AccountNotFoundException(accountId)
        }
        val pageable = PageRequest.of(
            page.coerceAtLeast(0),
            size.coerceIn(1, MAX_PAGE_SIZE),
            Sort.by(Sort.Direction.DESC, "createdAt", "id"),
        )
        val result = ledgerEntryRepository.findByAccountId(accountId, pageable)
        return PageResponse(
            items = result.content.map { it.toResponse() },
            page = result.number,
            size = result.size,
            totalElements = result.totalElements,
            totalPages = result.totalPages,
        )
    }

    companion object {
        private const val MAX_PAGE_SIZE = 100
    }
}