package com.medicare.entity;

import com.medicare.enums.*;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;

@Entity
@Table(name = "lab_requests")
@Getter @Setter
public class LabRequest {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false) @JoinColumn(name = "patient_id")
    private Patient patient;

    @ManyToOne @JoinColumn(name = "consultation_id")
    private Consultation consultation;

    @ManyToOne(optional = false) @JoinColumn(name = "doctor_id")
    private Doctor doctor;

    @ManyToOne(optional = false) @JoinColumn(name = "test_id")
    private LabTest test;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Priority priority = Priority.ROUTINE;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private LabStatus status = LabStatus.REQUESTED;

    private LocalDateTime requestedAt = LocalDateTime.now();

    @Column(length = 300)
    private String notes;

    @OneToOne(mappedBy = "request")
    private LabResult result;
}
