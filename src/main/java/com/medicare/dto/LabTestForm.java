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
public class LabTestForm {
    private Long id;
    @NotBlank(message = "Test name is required") @Size(max = 120) private String name;
    @Size(max = 60) private String category;
    @NotNull(message = "Price is required") @DecimalMin("0.00") private BigDecimal price;
    private boolean active = true;
}
