package com.medicare.entity;

import com.medicare.enums.*;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;

@Entity
@Table(name = "medicines")
@Getter @Setter
public class Medicine {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 150)
    private String name;

    @Column(length = 80)
    private String category;

    @Column(length = 30)
    private String unit = "tablet";

    @Column(precision = 12, scale = 2, nullable = false)
    private BigDecimal unitPrice = BigDecimal.ZERO;

    private int reorderLevel = 20;

    private boolean active = true;

    @OneToMany(mappedBy = "medicine")
    @OrderBy("expiryDate ASC")
    private List<MedicineBatch> batches = new ArrayList<>();

    /** Stock that can be dispensed (not expired). */
    public int getAvailableStock() {
        return batches.stream().filter(b -> !b.isExpired()).mapToInt(MedicineBatch::getQuantity).sum();
    }

    public int getTotalStock() { return batches.stream().mapToInt(MedicineBatch::getQuantity).sum(); }

    public boolean isLowStock() { return getAvailableStock() <= reorderLevel; }

    public boolean hasNearExpiry() {
        return batches.stream().anyMatch(b -> b.getQuantity() > 0 && (b.isExpired() || b.isNearExpiry()));
    }
}
