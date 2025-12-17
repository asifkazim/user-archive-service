package com.asif.userarchiveservice.exception;

import lombok.Getter;

/**
 * Error codes for the archive service.
 * Codes follow pattern: [CATEGORY]_[NUMBER]
 * Categories: VAL (validation), REQ (request), HTTP (protocol), AUTH (auth), 
 *             BIZ (business), INFRA (infrastructure), SYS (system)
 */
@Getter
public enum ErrorCode {

    // ========== Validation Errors (400) ==========
    VALIDATION_ERROR("VAL_001", "Validation failed"),
    INVALID_REQUEST_BODY("VAL_002", "Invalid request body"),
    MISSING_REQUIRED_FIELD("VAL_003", "Required field is missing"),

    // ========== Request Errors (400) ==========
    JSON_PARSE_ERROR("REQ_001", "Invalid JSON format"),
    MISSING_PARAMETER("REQ_002", "Required parameter missing"),
    TYPE_MISMATCH("REQ_003", "Parameter type mismatch"),

    // ========== HTTP Protocol Errors ==========
    METHOD_NOT_ALLOWED("HTTP_001", "HTTP method not allowed"),
    MEDIA_TYPE_NOT_SUPPORTED("HTTP_002", "Content-Type not supported"),
    NO_HANDLER("HTTP_003", "Endpoint not found"),

    // ========== Authentication/Authorization Errors (401/403) ==========
    UNAUTHORIZED("AUTH_001", "Authentication required"),
    INVALID_TOKEN("AUTH_002", "Invalid or expired access token"),
    FORBIDDEN("AUTH_003", "Access forbidden"),

    // ========== Business Logic Errors (404/409) ==========
    USER_NOT_FOUND("BIZ_001", "User not found"),
    USER_ALREADY_ARCHIVED("BIZ_002", "User already archived"),
    LDAP_PARENT_MISSING("BIZ_003", "LDAP parent organizational unit missing"),
    LDAP_OU_MISSING("BIZ_004", "LDAP organizational unit segment missing"),
    ARCHIVE_REJECTED("BIZ_005", "Archive operation rejected"),
    INVALID_USER_STATE("BIZ_006", "User is in invalid state for operation"),

    // ========== Infrastructure Errors (502/503) ==========
    DATABASE_UNAVAILABLE("INFRA_001", "Database unavailable"),
    DATABASE_CONNECTION_ERROR("INFRA_002", "Database connection error"),
    DATABASE_QUERY_ERROR("INFRA_003", "Database query execution failed"),
    DATABASE_TIMEOUT("INFRA_004", "Database operation timeout"),
    LDAP_UNAVAILABLE("INFRA_005", "LDAP service unavailable"),
    LDAP_CONNECTION_ERROR("INFRA_006", "LDAP connection error"),
    LDAP_OPERATION_ERROR("INFRA_007", "LDAP operation failed"),
    LDAP_TIMEOUT("INFRA_008", "LDAP operation timeout"),
    LDAP_ROLLBACK_FAILED("INFRA_009", "LDAP rollback operation failed"),

    // ========== System Errors (500) ==========
    INTERNAL_ERROR("SYS_001", "Internal system error"),
    SERVICE_UNAVAILABLE("SYS_002", "Service temporarily unavailable"),
    CONFIGURATION_ERROR("SYS_003", "System configuration error");

    private final String code;
    private final String defaultMessage;

    ErrorCode(String code, String defaultMessage) {
        this.code = code;
        this.defaultMessage = defaultMessage;
    }
}
