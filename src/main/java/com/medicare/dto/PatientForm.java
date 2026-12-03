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
public class PatientForm {
    private Long id;
    @NotBlank(message = "Full name is required") @Size(max = 120)
    private String fullName;
    @NotNull(message = "Date of birth is required") @Past(message = "Date of birth must be in the past")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate dateOfBirth;
    @NotNull(message = "Please select a gender")
    private Gender gender;
    @NotBlank(message = "Phone number is required")
    @Pattern(regexp = "^[+0-9][0-9 \\-]{6,18}$", message = "Enter a valid phone number")
    private String phone;
    @Email(message = "Enter a valid email address") @Size(max = 120)
    private String email;
    @Size(max = 300) private String address;
    @Size(max = 10) private String bloodGroup;
    @Size(max = 120) private String emergencyContactName;
    @Size(max = 30) private String emergencyContactPhone;
    @Size(max = 1000) private String medicalBackground;
    @Size(max = 500) private String allergies;
    private boolean createAccount;
    private String password;
}
