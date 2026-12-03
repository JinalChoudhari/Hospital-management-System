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
public class PaymentForm {
    @NotNull(message = "Amount is required") @DecimalMin(value = "0.01", message = "Amount must be positive") private BigDecimal amount;
    @NotNull private PaymentMethod method = PaymentMethod.CASH;
    @Size(max = 100) private String reference;
}
