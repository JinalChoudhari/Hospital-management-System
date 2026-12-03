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
public class ConsultationForm {
    private Long appointmentId;
    @NotBlank(message = "Symptoms are required") @Size(max = 1000) private String symptoms;
    @Size(max = 1000) private String observations;
    @NotBlank(message = "Diagnosis is required") @Size(max = 1000) private String diagnosis;
    @Size(max = 1000) private String treatmentPlan;
    @Valid private List<PrescriptionItemForm> items = new ArrayList<>();
    private String prescriptionNotes;
    private List<Long> labTestIds = new ArrayList<>();
    private Priority labPriority = Priority.ROUTINE;
}
