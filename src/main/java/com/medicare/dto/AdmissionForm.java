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
public class AdmissionForm {
    @NotNull(message = "Select a patient") private Long patientId;
    @NotNull(message = "Select the responsible doctor") private Long doctorId;
    @NotNull(message = "Select a bed") private Long bedId;
    @NotBlank(message = "Reason for admission is required") @Size(max = 500) private String reason;
    @Size(max = 200) private String nursingAssignment;
}
