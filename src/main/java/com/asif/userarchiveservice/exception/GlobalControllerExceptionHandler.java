package com.asif.userarchiveservice.exception;

import com.asif.userarchiveservice.dto.ErrorDto;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.ldap.NameNotFoundException;
import org.springframework.ldap.UncategorizedLdapException;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.NoHandlerFoundException;

import java.sql.SQLException;
import java.sql.SQLTimeoutException;
import java.util.stream.Collectors;

/**
 * Global exception handler for the archive service.
 * Handles all exceptions and maps them to appropriate error codes and HTTP statuses.
 */
@Slf4j
@RestControllerAdvice
public class GlobalControllerExceptionHandler {

    // ========== Business Logic Exceptions ==========

    @ExceptionHandler(ArchiveRejectedException.class)
    public ResponseEntity<ErrorDto> handleArchiveRejected(ArchiveRejectedException ex,
                                                          HttpServletRequest request) {
        log.warn("Archive rejected: path={}, msg={}", request.getRequestURI(), ex.getMessage());
        return build(ErrorCode.ARCHIVE_REJECTED, HttpStatus.CONFLICT, request, ex.getMessage(), null);
    }

    @ExceptionHandler(UserNotFoundException.class)
    public ResponseEntity<ErrorDto> handleUserNotFound(UserNotFoundException ex,
                                                       HttpServletRequest request) {
        log.debug("User not found: path={}, msg={}", request.getRequestURI(), ex.getMessage());
        return build(ErrorCode.USER_NOT_FOUND, HttpStatus.NOT_FOUND, request, ex.getMessage(), null);
    }

    @ExceptionHandler(ConflictException.class)
    public ResponseEntity<ErrorDto> handleConflict(ConflictException ex,
                                                   HttpServletRequest request) {
        log.warn("Conflict detected: path={}, msg={}", request.getRequestURI(), ex.getMessage());
        return build(ErrorCode.LDAP_PARENT_MISSING, HttpStatus.CONFLICT, request, ex.getMessage(), null);
    }

    @ExceptionHandler(LdapException.class)
    public ResponseEntity<ErrorDto> handleLdapException(LdapException ex,
                                                        HttpServletRequest request) {
        log.error("LDAP operation failed: path={}, msg={}", request.getRequestURI(), ex.getMessage(), ex);
        return build(ErrorCode.LDAP_OPERATION_ERROR, HttpStatus.BAD_GATEWAY, request, ex.getMessage(), null);
    }

    @ExceptionHandler(UnauthorizedException.class)
    public ResponseEntity<ErrorDto> handleUnauthorized(UnauthorizedException ex,
                                                       HttpServletRequest request) {
        log.warn("Unauthorized access: path={}, msg={}", request.getRequestURI(), ex.getMessage());
        return build(ErrorCode.UNAUTHORIZED, HttpStatus.UNAUTHORIZED, request, ex.getMessage(), null);
    }

    // ========== Validation Exceptions ==========

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorDto> handleValidationException(MethodArgumentNotValidException ex,
                                                              HttpServletRequest request) {
        String validationErrors = ex.getBindingResult().getAllErrors().stream()
                .map(error -> {
                    if (error instanceof FieldError) {
                        FieldError fieldError = (FieldError) error;
                        return String.format("%s: %s", fieldError.getField(), fieldError.getDefaultMessage());
                    } else {
                        ObjectError objectError = error;
                        return String.format("%s: %s", objectError.getObjectName(), objectError.getDefaultMessage());
                    }
                })
                .collect(Collectors.joining(", "));

        log.debug("Validation failed: path={}, errors={}", request.getRequestURI(), validationErrors);
        return build(ErrorCode.VALIDATION_ERROR, HttpStatus.BAD_REQUEST, request, "Validation failed", validationErrors);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ErrorDto> handleConstraintViolation(ConstraintViolationException ex,
                                                              HttpServletRequest request) {
        String violations = ex.getConstraintViolations().stream()
                .map(ConstraintViolation::getMessage)
                .collect(Collectors.joining(", "));

        log.debug("Constraint violation: path={}, violations={}", request.getRequestURI(), violations);
        return build(ErrorCode.VALIDATION_ERROR, HttpStatus.BAD_REQUEST, request, "Validation constraint violation", violations);
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ErrorDto> handleMissingParameter(MissingServletRequestParameterException ex,
                                                            HttpServletRequest request) {
        log.debug("Missing parameter: path={}, param={}", request.getRequestURI(), ex.getParameterName());
        return build(ErrorCode.MISSING_PARAMETER, HttpStatus.BAD_REQUEST, request,
                String.format("Required parameter '%s' is missing", ex.getParameterName()), ex.getMessage());
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorDto> handleTypeMismatch(MethodArgumentTypeMismatchException ex,
                                                       HttpServletRequest request) {
        log.debug("Type mismatch: path={}, param={}", request.getRequestURI(), ex.getName());
        return build(ErrorCode.TYPE_MISMATCH, HttpStatus.BAD_REQUEST, request,
                String.format("Parameter '%s' has invalid type", ex.getName()), ex.getMessage());
    }

    // ========== HTTP Protocol Exceptions ==========

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ErrorDto> handleMethodNotAllowed(HttpRequestMethodNotSupportedException ex,
                                                           HttpServletRequest request) {
        log.debug("Method not allowed: path={}, method={}", request.getRequestURI(), ex.getMethod());
        return build(ErrorCode.METHOD_NOT_ALLOWED, HttpStatus.METHOD_NOT_ALLOWED, request, ex.getMessage(), null);
    }

    @ExceptionHandler(NoHandlerFoundException.class)
    public ResponseEntity<ErrorDto> handleNoHandler(NoHandlerFoundException ex,
                                                    HttpServletRequest request) {
        log.debug("No handler found: path={}", request.getRequestURI());
        return build(ErrorCode.NO_HANDLER, HttpStatus.NOT_FOUND, request, "Endpoint not found", ex.getMessage());
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ErrorDto> handleMediaTypeNotSupported(HttpMediaTypeNotSupportedException ex,
                                                                 HttpServletRequest request) {
        log.debug("Media type not supported: path={}, contentType={}", request.getRequestURI(), ex.getContentType());
        return build(ErrorCode.MEDIA_TYPE_NOT_SUPPORTED, HttpStatus.UNSUPPORTED_MEDIA_TYPE, request, ex.getMessage(), null);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorDto> handleMessageNotReadable(HttpMessageNotReadableException ex,
                                                             HttpServletRequest request) {
        log.warn("Message not readable: path={}, msg={}", request.getRequestURI(), ex.getMessage());
        return build(ErrorCode.JSON_PARSE_ERROR, HttpStatus.BAD_REQUEST, request, "Invalid JSON format in request body", ex.getMessage());
    }

    // ========== Database Exceptions ==========

    @ExceptionHandler(QueryTimeoutException.class)
    public ResponseEntity<ErrorDto> handleQueryTimeout(QueryTimeoutException ex,
                                                      HttpServletRequest request) {
        log.error("Database query timeout: path={}, msg={}", request.getRequestURI(), ex.getMessage(), ex);
        return build(ErrorCode.DATABASE_TIMEOUT, HttpStatus.GATEWAY_TIMEOUT, request, "Database operation timed out", ex.getMessage());
    }

    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<ErrorDto> handleDataAccessException(DataAccessException ex,
                                                              HttpServletRequest request) {
        // Check for SQL timeout
        Throwable rootCause = ex.getRootCause();
        if (rootCause instanceof SQLTimeoutException || 
            (rootCause instanceof SQLException && ((SQLException) rootCause).getErrorCode() == 0)) {
            log.error("Database timeout: path={}, msg={}", request.getRequestURI(), ex.getMessage(), ex);
            return build(ErrorCode.DATABASE_TIMEOUT, HttpStatus.GATEWAY_TIMEOUT, request, "Database operation timed out", ex.getMessage());
        }

        log.error("Database access error: path={}, msg={}", request.getRequestURI(), ex.getMessage(), ex);
        return build(ErrorCode.DATABASE_UNAVAILABLE, HttpStatus.BAD_GATEWAY, request, "Database operation failed", ex.getMessage());
    }

    // ========== LDAP Exceptions ==========

    @ExceptionHandler(UncategorizedLdapException.class)
    public ResponseEntity<ErrorDto> handleUncategorizedLdapException(UncategorizedLdapException ex,
                                                                     HttpServletRequest request) {
        log.error("Uncategorized LDAP error: path={}, msg={}", request.getRequestURI(), ex.getMessage(), ex);
        return build(ErrorCode.LDAP_OPERATION_ERROR, HttpStatus.BAD_GATEWAY, request, "LDAP operation failed", ex.getMessage());
    }

    @ExceptionHandler(NameNotFoundException.class)
    public ResponseEntity<ErrorDto> handleLdapNameNotFound(NameNotFoundException ex,
                                                           HttpServletRequest request) {
        log.debug("LDAP name not found: path={}, msg={}", request.getRequestURI(), ex.getMessage());
        return build(ErrorCode.USER_NOT_FOUND, HttpStatus.NOT_FOUND, request, "User not found in LDAP", ex.getMessage());
    }

    // ========== Generic Exception Handler (Must be last) ==========

    @ExceptionHandler(Throwable.class)
    public ResponseEntity<ErrorDto> handleGenericException(Throwable ex,
                                                          HttpServletRequest request) {
        log.error("Unexpected error: path={}, exception={}, msg={}", 
                request.getRequestURI(), ex.getClass().getSimpleName(), ex.getMessage(), ex);
        return build(ErrorCode.INTERNAL_ERROR, HttpStatus.INTERNAL_SERVER_ERROR, request, "An unexpected error occurred", ex.getMessage());
    }

    // ========== Helper Method ==========

    private ResponseEntity<ErrorDto> build(ErrorCode code, HttpStatus status,
                                           HttpServletRequest request, String message,
                                           String details) {
        ErrorDto dto = ErrorDto.of(code, request.getRequestURI(), message, details);
        return ResponseEntity.status(status).body(dto);
    }
}
