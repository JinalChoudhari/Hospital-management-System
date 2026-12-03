package com.medicare.service;

/** Password policy: at least 8 characters with upper case, lower case and a digit. */
public final class PasswordRules {
    private PasswordRules() {}

    public static boolean isValid(String pw) {
        return pw != null && pw.matches("^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d).{8,}$");
    }

    public static final String MESSAGE = "Password needs at least 8 characters with upper case, lower case and a digit.";
}
