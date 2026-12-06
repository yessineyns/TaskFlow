package com.taskflow.common.exception;

/** One invalid request field, listed in the "errors" array of a validation problem. */
public record FieldError(String field, String message) {
}
