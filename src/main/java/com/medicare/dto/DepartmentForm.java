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
public class DepartmentForm {
    private Long id;
    @NotBlank(message = "Department name is required") @Size(max = 100)
    private String name;
    @Size(max = 500) private String description;
    @Size(max = 30) private String phone;
    @Size(max = 100) private String location;
    private boolean active = true;
}
