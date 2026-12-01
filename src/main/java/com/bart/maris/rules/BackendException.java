package com.bart.maris.rules;

/** A backend call that did not go through (the service was down, or it answered with an error code). */
public class BackendException extends RuntimeException {
    public BackendException(String message, Throwable cause) {
        super(message, cause);
    }
}
