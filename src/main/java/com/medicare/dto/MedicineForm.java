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
public class MedicineForm {
    private Long id;
    @NotBlank(message = "Medicine name is required") @Size(max = 150) private String name;
    @Size(max = 80) private String category;
    @Size(max = 30) private String unit = "tablet";
    @NotNull(message = "Unit price is required") @DecimalMin("0.00") private BigDecimal unitPrice;
    @Min(0) private int reorderLevel = 20;
    private boolean active = true;
}
