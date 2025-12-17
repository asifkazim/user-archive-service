package com.asif.userarchiveservice.exception;

public class LdapException extends RuntimeException {
    public LdapException(String s) {
        super(s);
    }

    public LdapException(String message, Throwable cause) {
        super(message, cause);
    }
}
