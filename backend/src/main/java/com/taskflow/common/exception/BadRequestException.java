package com.taskflow.common.exception;

import org.springframework.http.HttpStatus;

/** A request that is well formed but breaks a business rule, such as a wrong current password. */
public class BadRequestException extends ApiException {

    public BadRequestException(String detail) {
        super(HttpStatus.BAD_REQUEST, "bad-request", "Bad request", detail);
    }
}
