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
public class InvoiceItemForm {
    @NotBlank(message = "Description is required") @Size(max = 200) private String description;
    private ChargeType type = ChargeType.OTHER;
    @Min(1) private int quantity = 1;
    @NotNull @DecimalMin("0.00") private BigDecimal unitPrice = BigDecimal.ZERO;
}
