package com.recipehub.exception;

/**
 * Thrown when an operation violates a uniqueness or state constraint (e.g., duplicate email or review).
 */
public class ConflictException extends RuntimeException {
    public ConflictException(String message) {
        super(message);
    }
}
