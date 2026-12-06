package com.taskflow.auth.dto;

import com.taskflow.common.validation.StrongPassword;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Self sign-up. There is deliberately no role field: new accounts are always Employees. */
public record RegisterRequest(
        @NotBlank @Email @Size(max = 255)
        String email,

        @StrongPassword
        String password,

        @NotBlank @Size(max = 100)
        String firstName,

        @NotBlank @Size(max = 100)
        String lastName) {

    /** Keeps the password out of logs if the request is ever printed. */
    @Override
    public String toString() {
        return "RegisterRequest[email=" + email + ", firstName=" + firstName + ", lastName=" + lastName + "]";
    }
}
