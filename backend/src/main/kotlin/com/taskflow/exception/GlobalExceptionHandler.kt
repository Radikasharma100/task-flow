package com.taskflow.exception

import com.fasterxml.jackson.databind.exc.InvalidFormatException
import com.fasterxml.jackson.databind.exc.MismatchedInputException
import com.taskflow.dto.ErrorResponse
import com.taskflow.dto.FieldErrorDetail
import jakarta.servlet.http.HttpServletRequest
import org.slf4j.LoggerFactory
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.http.converter.HttpMessageNotReadableException
import org.springframework.security.access.AccessDeniedException
import org.springframework.web.HttpRequestMethodNotSupportedException
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.MissingServletRequestParameterException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException
import org.springframework.web.servlet.resource.NoResourceFoundException
import java.time.Instant

@RestControllerAdvice
class GlobalExceptionHandler {
    private val log = LoggerFactory.getLogger(javaClass)

    @ExceptionHandler(ApiException::class)
    fun handleApi(ex: ApiException, request: HttpServletRequest): ResponseEntity<ErrorResponse> =
        build(ex.status, ex.message ?: ex.status.reasonPhrase, request, ex.fieldErrors)

    @ExceptionHandler(MethodArgumentNotValidException::class)
    fun handleValidation(ex: MethodArgumentNotValidException, request: HttpServletRequest): ResponseEntity<ErrorResponse> {
        val fieldErrors = ex.bindingResult.fieldErrors.map {
            FieldErrorDetail(it.field, it.defaultMessage ?: "Invalid value")
        }
        return build(HttpStatus.BAD_REQUEST, "Validation failed", request, fieldErrors)
    }

    @ExceptionHandler(HttpMessageNotReadableException::class)
    fun handleUnreadable(ex: HttpMessageNotReadableException, request: HttpServletRequest): ResponseEntity<ErrorResponse> {
        val cause = ex.cause
        val fieldErrors = when (cause) {
            is InvalidFormatException -> {
                val field = cause.path.joinToString(".") { it.fieldName ?: "[${it.index}]" }
                val allowed = cause.targetType?.takeIf { it.isEnum }?.enumConstants?.joinToString(", ")
                val message = if (allowed != null) {
                    "Invalid value '${cause.value}'. Allowed values: $allowed"
                } else {
                    "Invalid value '${cause.value}'"
                }
                listOf(FieldErrorDetail(field, message))
            }
            is MismatchedInputException -> {
                val field = cause.path.joinToString(".") { it.fieldName ?: "[${it.index}]" }
                if (field.isNotEmpty()) listOf(FieldErrorDetail(field, "Invalid value")) else emptyList()
            }
            else -> emptyList()
        }
        val message = if (fieldErrors.isEmpty()) "Malformed request body" else "Validation failed"
        return build(HttpStatus.BAD_REQUEST, message, request, fieldErrors)
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException::class)
    fun handleTypeMismatch(ex: MethodArgumentTypeMismatchException, request: HttpServletRequest): ResponseEntity<ErrorResponse> {
        val type = ex.requiredType
        val message = if (type != null && type.isEnum) {
            "Invalid value '${ex.value}'. Allowed values: ${type.enumConstants.joinToString(", ")}"
        } else {
            "Invalid value '${ex.value}'"
        }
        return build(HttpStatus.BAD_REQUEST, "Validation failed", request, listOf(FieldErrorDetail(ex.name, message)))
    }

    @ExceptionHandler(MissingServletRequestParameterException::class)
    fun handleMissingParam(ex: MissingServletRequestParameterException, request: HttpServletRequest): ResponseEntity<ErrorResponse> =
        build(
            HttpStatus.BAD_REQUEST,
            "Validation failed",
            request,
            listOf(FieldErrorDetail(ex.parameterName, "Parameter is required")),
        )

    @ExceptionHandler(AccessDeniedException::class)
    fun handleAccessDenied(ex: AccessDeniedException, request: HttpServletRequest): ResponseEntity<ErrorResponse> =
        build(HttpStatus.FORBIDDEN, "Access denied", request)

    @ExceptionHandler(NoResourceFoundException::class)
    fun handleNoResource(ex: NoResourceFoundException, request: HttpServletRequest): ResponseEntity<ErrorResponse> =
        build(HttpStatus.NOT_FOUND, "Resource not found", request)

    @ExceptionHandler(HttpRequestMethodNotSupportedException::class)
    fun handleMethod(ex: HttpRequestMethodNotSupportedException, request: HttpServletRequest): ResponseEntity<ErrorResponse> =
        build(HttpStatus.METHOD_NOT_ALLOWED, ex.message ?: "Method not allowed", request)

    @ExceptionHandler(Exception::class)
    fun handleUnexpected(ex: Exception, request: HttpServletRequest): ResponseEntity<ErrorResponse> {
        // Spring MVC exceptions (415, 406, ResponseStatusException, ...) carry their own status — keep it.
        if (ex is org.springframework.web.ErrorResponse) {
            val status = HttpStatus.valueOf(ex.statusCode.value())
            return build(status, ex.body.detail ?: status.reasonPhrase, request)
        }
        log.error("Unhandled error on {} {}", request.method, request.requestURI, ex)
        return build(HttpStatus.INTERNAL_SERVER_ERROR, "An unexpected error occurred", request)
    }

    private fun build(
        status: HttpStatus,
        message: String,
        request: HttpServletRequest,
        fieldErrors: List<FieldErrorDetail> = emptyList(),
    ): ResponseEntity<ErrorResponse> =
        ResponseEntity.status(status).body(
            ErrorResponse(
                timestamp = Instant.now(),
                status = status.value(),
                error = status.reasonPhrase,
                message = message,
                path = request.requestURI,
                fieldErrors = fieldErrors,
            ),
        )
}
