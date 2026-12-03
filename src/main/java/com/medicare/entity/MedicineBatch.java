package com.medicare.entity;

import com.medicare.enums.*;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;

@Entity
@Table(name = "medicine_batches")
@Getter @Setter
public class MedicineBatch {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false) @JoinColumn(name = "medicine_id")
    private Medicine medicine;

    @Column(nullable = false, length = 50)
    private String batchNumber;

    private LocalDate receivedDate = LocalDate.now();

    @Column(nullable = false)
    private LocalDate expiryDate;

    private int quantity;
    private int initialQuantity;

    public boolean isExpired() { return expiryDate != null && expiryDate.isBefore(LocalDate.now()); }

    public boolean isNearExpiry() {
        return expiryDate != null && !isExpired() && expiryDate.isBefore(LocalDate.now().plusDays(90));
    }

    /** Derived status: AVAILABLE, LOW_STOCK or EXPIRED. */
    public String getStatus() {
        if (isExpired()) return "EXPIRED";
        if (quantity <= Math.max(1, initialQuantity / 10)) return "LOW_STOCK";
        return "AVAILABLE";
    }
}
