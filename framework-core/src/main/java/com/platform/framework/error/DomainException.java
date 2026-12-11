package com.platform.framework.error;

import java.net.URI;
import org.springframework.http.HttpStatus;

/**
 * Base exception for domain and application errors that map directly to RFC 9457 ProblemDetail responses.
 */
public abstract class DomainException extends RuntimeException {

    private final HttpStatus status;
    private final String errorCode;
    private final URI type;

    protected DomainException(HttpStatus status, String errorCode, String message) {
        this(status, errorCode, message, URI.create("urn:problem-type:" + errorCode.toLowerCase()));
    }

    protected DomainException(HttpStatus status, String errorCode, String message, URI type) {
        super(message);
        this.status = status;
        this.errorCode = errorCode;
        this.type = type;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getErrorCode() {
        return errorCode;
    }

    public URI getType() {
        return type;
    }
}
