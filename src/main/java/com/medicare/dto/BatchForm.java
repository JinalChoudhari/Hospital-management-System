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
public class BatchForm {
    @NotNull private Long medicineId;
    @NotBlank(message = "Batch number is required") @Size(max = 50) private String batchNumber;
    @NotNull(message = "Expiry date is required") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) private LocalDate expiryDate;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) private LocalDate receivedDate = LocalDate.now();
    @Min(value = 1, message = "Quantity must be at least 1") private int quantity;
}
