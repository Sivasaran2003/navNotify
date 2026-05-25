package com.siva.navNotify.exception;

/**
 * Custom exception representing a transient server-side error from the MF API.
 * This exception is retryable — Spring Retry will catch it and retry the operation.
 *
 * NOT used for 4xx client errors (which indicate a bad request and should not be retried).
 */
public class MfApiServerException extends RuntimeException {

    public MfApiServerException(String message) {
        super(message);
    }

    public MfApiServerException(String message, Throwable cause) {
        super(message, cause);
    }
}

