package com.ledger.ledger_backend.transfer

import org.springframework.dao.DataIntegrityViolationException
import org.springframework.stereotype.Component

/**
 * Deliberately NOT transactional. A unique-key violation aborts the surrounding
 * transaction, so it has to be handled outside of it.
 */
@Component
class IdempotentExecutor(
    private val transferRepository: TransferRepository,
) {

    fun run(idempotencyKey: String?, action: () -> TransferResult): TransferResult =
        try {
            action()
        } catch (e: DataIntegrityViolationException) {
            if (idempotencyKey != null && transferRepository.existsByIdempotencyKey(idempotencyKey)) {
                action()
            } else {
                throw e
            }
        }
}