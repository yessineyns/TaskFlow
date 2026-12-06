package com.taskflow.common.exception;

import org.springframework.http.HttpStatus;

public class ResourceNotFoundException extends ApiException {

    public ResourceNotFoundException(String resource, Object id) {
        super(HttpStatus.NOT_FOUND, "not-found", "Resource not found", resource + " " + id + " was not found");
    }
}
