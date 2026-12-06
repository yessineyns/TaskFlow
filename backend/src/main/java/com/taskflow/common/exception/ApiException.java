package com.taskflow.common.exception;

import org.springframework.http.HttpStatus;

/**
 * Base class for errors the API reports on purpose. Each subclass fixes its HTTP status,
 * a short type slug (used in the Problem Details "type" URI) and a title.
 */
public abstract class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final String type;
    private final String title;

    protected ApiException(HttpStatus status, String type, String title, String detail) {
        super(detail);
        this.status = status;
        this.type = type;
        this.title = title;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getType() {
        return type;
    }

    public String getTitle() {
        return title;
    }
}
