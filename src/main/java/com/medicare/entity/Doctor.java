package com.medicare.entity;

import com.medicare.enums.*;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;

@Entity
@Table(name = "doctors")
@Getter @Setter
public class Doctor {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, length = 20)
    private String doctorCode;

    @OneToOne(optional = false)
    @JoinColumn(name = "user_id", unique = true)
    private User user;

    @ManyToOne(optional = false)
    @JoinColumn(name = "department_id")
    private Department department;

    @Column(length = 30)
    private String phone;

    @Column(length = 150)
    private String qualification;

    @Column(length = 100)
    private String specialization;

    @Column(precision = 12, scale = 2, nullable = false)
    private BigDecimal consultationFee = BigDecimal.ZERO;

    /** Comma separated list such as MON,TUE,WED */
    @Column(length = 40)
    private String availableDays = "MON,TUE,WED,THU,FRI";

    private LocalTime startTime = LocalTime.of(9, 0);
    private LocalTime endTime = LocalTime.of(17, 0);
    private int slotMinutes = 30;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private DoctorAvailability availability = DoctorAvailability.AVAILABLE;

    private boolean active = true;

    public String getName() { return user.getFullName(); }

    public List<String> getDayList() {
        if (availableDays == null || availableDays.isBlank()) return List.of();
        return Arrays.asList(availableDays.split(","));
    }
}
