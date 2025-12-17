package com.asif.userarchiveservice.dto;

import com.asif.userarchiveservice.exception.ErrorCode;

import java.time.OffsetDateTime;


public record ErrorDto(
        String code,
        String error,
        String message,
        String path,
        OffsetDateTime timestamp,
        String details
) {

    public static ErrorDto of(ErrorCode code, String path, String message, String details) {
        return new ErrorDto(code.getCode(),
                code.name(),
                message != null ? message : code.getDefaultMessage(),
                path,
                OffsetDateTime.now(),
                details);
    }


}
