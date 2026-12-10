package com.recipehub.exception;

/**
 * Thrown when an authenticated user attempts an action outside their role or resource ownership.
 */
public class UnauthorizedActionException extends RuntimeException {
    public UnauthorizedActionException(String message) {
        super(message);
    }
}
