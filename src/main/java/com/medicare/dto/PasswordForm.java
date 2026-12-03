package com.medicare.dto;

import com.medicare.enums.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.multipart.MultipartFile;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;

@Getter @Setter
public class PasswordForm {
    @NotBlank(message = "Enter your current password") private String currentPassword;
    @NotBlank(message = "Enter a new password")
    @Pattern(regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d).{8,}$", message = "Use at least 8 characters with upper, lower case letters and a digit")
    private String newPassword;
    @NotBlank(message = "Confirm the new password") private String confirmPassword;
}
