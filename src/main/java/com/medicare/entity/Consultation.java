package com.medicare.entity;

import com.medicare.enums.*;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;

@Entity
@Table(name = "consultations")
@Getter @Setter
public class Consultation {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(optional = false) @JoinColumn(name = "appointment_id", unique = true)
    private Appointment appointment;

    @ManyToOne(optional = false) @JoinColumn(name = "patient_id")
    private Patient patient;

    @ManyToOne(optional = false) @JoinColumn(name = "doctor_id")
    private Doctor doctor;

    @Column(length = 1000)
    private String symptoms;

    @Column(length = 1000)
    private String observations;

    @Column(length = 1000)
    private String diagnosis;

    @Column(length = 1000)
    private String treatmentPlan;

    private LocalDateTime createdAt = LocalDateTime.now();
    private LocalDateTime updatedAt = LocalDateTime.now();
}
