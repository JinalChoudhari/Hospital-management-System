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
public class StaffForm {
    private Long id;
    @NotBlank(message = "Full name is required") @Size(max = 120)
    private String fullName;
    @NotBlank(message = "Email is required") @Email(message = "Enter a valid email address")
    private String email;
    private String password;
    @NotNull(message = "Select a role")
    private Role role = Role.RECEPTIONIST;
    private Long departmentId;
    @Size(max = 100) private String designation;
    @Size(max = 30) private String phone;
    @Size(max = 300) private String address;
}
