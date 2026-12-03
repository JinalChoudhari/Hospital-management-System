package com.medicare.entity;

import com.medicare.enums.*;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;

@Entity
@Table(name = "stock_movements")
@Getter @Setter
public class StockMovement {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false) @JoinColumn(name = "medicine_id")
    private Medicine medicine;

    @ManyToOne @JoinColumn(name = "batch_id")
    private MedicineBatch batch;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StockMovementType type;

    /** Positive for stock added, negative for stock removed. */
    private int quantity;

    @Column(length = 200)
    private String reference;

    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(length = 120)
    private String createdBy;
}
