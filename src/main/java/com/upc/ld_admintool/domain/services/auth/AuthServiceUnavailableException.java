package com.upc.ld_admintool.domain.services.auth;

/** The Learning Dashboard could not be asked whether a login is valid. */
public class AuthServiceUnavailableException extends RuntimeException {

    public AuthServiceUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
