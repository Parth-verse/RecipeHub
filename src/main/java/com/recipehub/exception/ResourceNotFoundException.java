package com.recipehub.exception;

/**
 * Thrown when a requested entity (Recipe, User, Review) does not exist.
 */
public class ResourceNotFoundException extends RuntimeException {
    public ResourceNotFoundException(String message) {
        super(message);
    }
}
