package com.medicare.entity;

import com.medicare.enums.*;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;

@Entity
@Table(name = "prescription_items")
@Getter @Setter
public class PrescriptionItem {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false) @JoinColumn(name = "prescription_id")
    private Prescription prescription;

    /** Linked catalogue medicine (optional - only when the name matches the pharmacy catalogue). */
    @ManyToOne @JoinColumn(name = "medicine_id")
    private Medicine medicine;

    @Column(nullable = false, length = 150)
    private String medicineName;

    @Column(length = 60)
    private String dosage;

    @Column(length = 60)
    private String frequency;

    @Column(length = 60)
    private String duration;

    @Column(length = 300)
    private String instructions;

    private int quantity = 1;

    private boolean dispensed = false;
}
