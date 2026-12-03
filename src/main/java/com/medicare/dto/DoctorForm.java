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
public class DoctorForm {
    private Long id;
    @NotBlank(message = "Full name is required") @Size(max = 120)
    private String fullName;
    @NotBlank(message = "Email is required") @Email(message = "Enter a valid email address")
    private String email;
    private String password;
    @Size(max = 30) private String phone;
    @Size(max = 150) private String qualification;
    @NotBlank(message = "Specialization is required") @Size(max = 100)
    private String specialization;
    @NotNull(message = "Select a department")
    private Long departmentId;
    @NotNull(message = "Consultation fee is required") @DecimalMin(value = "0.00", message = "Fee cannot be negative")
    private BigDecimal consultationFee;
    private List<String> availableDays = new ArrayList<>();
    @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) private LocalTime startTime = LocalTime.of(9, 0);
    @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) private LocalTime endTime = LocalTime.of(17, 0);
    @Min(value = 10, message = "Slot must be at least 10 minutes") @Max(120)
    private int slotMinutes = 30;
    private DoctorAvailability availability = DoctorAvailability.AVAILABLE;
    private boolean active = true;
}
