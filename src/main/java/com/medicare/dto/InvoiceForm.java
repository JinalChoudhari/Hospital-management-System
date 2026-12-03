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
public class InvoiceForm {
    @NotNull(message = "Select a patient") private Long patientId;
    @DecimalMin("0.00") private BigDecimal discount = BigDecimal.ZERO;
    @Size(max = 300) private String notes;
    @Valid private InvoiceItemForm item = new InvoiceItemForm();
}
