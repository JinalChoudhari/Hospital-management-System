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
public class AppointmentForm {
    private Long id;
    @NotNull(message = "Select a patient") private Long patientId;
    @NotNull(message = "Select a department") private Long departmentId;
    @NotNull(message = "Select a doctor") private Long doctorId;
    @NotNull(message = "Select a date") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate date;
    @NotBlank(message = "Select a time slot") private String time;
    @Size(max = 300) private String reason;
    @Size(max = 500) private String notes;
}
