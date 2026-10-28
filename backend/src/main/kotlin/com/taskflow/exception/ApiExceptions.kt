package com.taskflow.exception

import com.taskflow.dto.FieldErrorDetail
import org.springframework.http.HttpStatus

/** Base type for errors the API reports deliberately; the global handler turns them into [com.taskflow.dto.ErrorResponse]. */
abstract class ApiException(
    val status: HttpStatus,
    message: String,
    val fieldErrors: List<FieldErrorDetail> = emptyList(),
) : RuntimeException(message)

class ResourceNotFoundException(message: String) : ApiException(HttpStatus.NOT_FOUND, message)

class ForbiddenException(message: String) : ApiException(HttpStatus.FORBIDDEN, message)

class InvalidCredentialsException : ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password")

class ConflictException(message: String, fieldErrors: List<FieldErrorDetail> = emptyList()) :
    ApiException(HttpStatus.CONFLICT, message, fieldErrors)

class BadRequestException(field: String, message: String) :
    ApiException(HttpStatus.BAD_REQUEST, "Validation failed", listOf(FieldErrorDetail(field, message)))
