package com.recipehub.exception;

/**
 * Wraps low-level JDBC SQLExceptions so internal SQL details are never leaked to API clients.
 */
public class DatabaseOperationException extends RuntimeException {
    public DatabaseOperationException(String message, Throwable cause) {
        super(message, cause);
    }
}
