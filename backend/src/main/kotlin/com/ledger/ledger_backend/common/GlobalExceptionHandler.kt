package com.ledger.ledger_backend.common

import com.ledger.ledger_backend.account.AccountNotFoundException
import org.springframework.http.HttpStatus
import org.springframework.http.ProblemDetail
import org.springframework.http.converter.HttpMessageNotReadableException
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.orm.ObjectOptimisticLockingFailureException
import org.springframework.dao.PessimisticLockingFailureException

@RestControllerAdvice
class GlobalExceptionHandler {

    @ExceptionHandler(AccountNotFoundException::class)
    fun handleNotFound(e: AccountNotFoundException): ProblemDetail =
        ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.message ?: "Resource not found").apply {
            title = "Resource not found"
        }

    @ExceptionHandler(MethodArgumentNotValidException::class)
    fun handleValidation(e: MethodArgumentNotValidException): ProblemDetail {
        val errors = e.bindingResult.fieldErrors
            .associate { it.field to (it.defaultMessage ?: "invalid value") }
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Validation failed").apply {
            title = "Invalid request"
            setProperty("errors", errors)
        }
    }

    @ExceptionHandler(HttpMessageNotReadableException::class)
    fun handleUnreadable(e: HttpMessageNotReadableException): ProblemDetail =
        ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Malformed or incomplete request body").apply {
            title = "Invalid request"
        }

    @ExceptionHandler(UnsupportedCurrencyException::class)
    fun handleUnsupportedCurrency(e: UnsupportedCurrencyException): ProblemDetail =
        ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.message ?: "Unsupported currency").apply {
            title = "Unsupported currency"
        }

    @ExceptionHandler(CurrencyMismatchException::class)
    fun handleCurrencyMismatch(e: CurrencyMismatchException): ProblemDetail =
        ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_ENTITY, e.message ?: "Currency mismatch").apply {
            title = "Currency mismatch"
        }

    @ExceptionHandler(InvalidTransferException::class)
    fun handleInvalidTransfer(e: InvalidTransferException): ProblemDetail =
        ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.message ?: "Invalid transfer").apply {
            title = "Invalid transfer"
        }

    @ExceptionHandler(ObjectOptimisticLockingFailureException::class)
    fun handleConcurrentModification(e: ObjectOptimisticLockingFailureException): ProblemDetail =
        ProblemDetail.forStatusAndDetail(
            HttpStatus.CONFLICT,
            "The account was modified by another request. Please retry.",
        ).apply {
            title = "Concurrent modification"
        }

    @ExceptionHandler(IdempotencyKeyReuseException::class)
    fun handleIdempotencyKeyReuse(e: IdempotencyKeyReuseException): ProblemDetail =
        ProblemDetail.forStatusAndDetail(
            HttpStatus.UNPROCESSABLE_ENTITY,
            e.message ?: "Idempotency key reused with different parameters",
        ).apply {
            title = "Idempotency key reused"
        }

    @ExceptionHandler(PessimisticLockingFailureException::class)
    fun handleLockFailure(e: PessimisticLockingFailureException): ProblemDetail =
        ProblemDetail.forStatusAndDetail(
            HttpStatus.SERVICE_UNAVAILABLE,
            "The account is busy. Please retry shortly.",
        ).apply {
            title = "Account busy"
        }
}