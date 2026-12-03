package com.medicare.entity;

import com.medicare.enums.*;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;

@Entity
@Table(name = "admissions")
@Getter @Setter
public class Admission {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, length = 20)
    private String admissionCode;

    @ManyToOne(optional = false) @JoinColumn(name = "patient_id")
    private Patient patient;

    @ManyToOne(optional = false) @JoinColumn(name = "doctor_id")
    private Doctor doctor;

    @ManyToOne(optional = false) @JoinColumn(name = "bed_id")
    private Bed bed;

    @Column(length = 500)
    private String reason;

    private LocalDateTime admittedAt = LocalDateTime.now();
    private LocalDateTime dischargedAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AdmissionStatus status = AdmissionStatus.ACTIVE;

    @Column(length = 200)
    private String nursingAssignment;

    @Column(length = 300)
    private String treatmentStatus;

    @Column(length = 2000)
    private String dischargeSummary;
}
