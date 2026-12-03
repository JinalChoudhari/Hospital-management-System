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
public class PrescriptionItemForm {
    @Size(max = 150) private String medicineName;
    @Size(max = 60) private String dosage;
    @Size(max = 60) private String frequency;
    @Size(max = 60) private String duration;
    @Size(max = 300) private String instructions;
    @Min(1) private int quantity = 1;
}
