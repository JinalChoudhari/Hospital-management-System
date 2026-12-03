package com.medicare.exception;

/** Thrown when a business rule is broken (e.g. slot already booked). Shown to the user as an error toast. */
public class BusinessException extends RuntimeException {
    public BusinessException(String message) { super(message); }
}
