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
public class SettingsForm {
    @NotBlank(message = "Hospital name is required") @Size(max = 120) private String hospitalName;
    @NotNull @DecimalMin("0.00") @DecimalMax("50.00") private BigDecimal taxPercent;
    @Min(1) @Max(365) private int bookingDaysAhead = 60;
    @Size(max = 200) private String hospitalAddress;
    @Size(max = 40) private String hospitalPhone;
}
