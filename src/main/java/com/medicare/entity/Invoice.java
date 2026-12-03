package com.medicare.entity;

import com.medicare.enums.*;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;

@Entity
@Table(name = "invoices")
@Getter @Setter
public class Invoice {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, length = 20)
    private String invoiceNumber;

    @ManyToOne(optional = false) @JoinColumn(name = "patient_id")
    private Patient patient;

    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(precision = 12, scale = 2, nullable = false)
    private BigDecimal subtotal = BigDecimal.ZERO;

    @Column(precision = 12, scale = 2, nullable = false)
    private BigDecimal discount = BigDecimal.ZERO;

    @Column(precision = 12, scale = 2, nullable = false)
    private BigDecimal tax = BigDecimal.ZERO;

    @Column(precision = 12, scale = 2, nullable = false)
    private BigDecimal total = BigDecimal.ZERO;

    @Column(precision = 12, scale = 2, nullable = false)
    private BigDecimal paidAmount = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PaymentStatus status = PaymentStatus.PENDING;

    @Column(length = 300)
    private String notes;

    @OneToMany(mappedBy = "invoice", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<InvoiceItem> items = new ArrayList<>();

    @OneToMany(mappedBy = "invoice")
    @OrderBy("paidAt ASC")
    private List<Payment> payments = new ArrayList<>();

    public BigDecimal getBalance() { return total.subtract(paidAmount); }

    /** Server-side calculation of all totals from the line items. */
    public void recalculate(BigDecimal taxPercent) {
        subtotal = items.stream().map(InvoiceItem::getLineTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (discount == null) discount = BigDecimal.ZERO;
        if (discount.compareTo(subtotal) > 0) discount = subtotal;
        BigDecimal taxable = subtotal.subtract(discount);
        BigDecimal pct = taxPercent == null ? BigDecimal.ZERO : taxPercent;
        tax = taxable.multiply(pct).divide(BigDecimal.valueOf(100), 2, java.math.RoundingMode.HALF_UP);
        total = taxable.add(tax);
        refreshStatus();
    }

    public void refreshStatus() {
        if (status == PaymentStatus.VOID) return;
        if (paidAmount.compareTo(BigDecimal.ZERO) <= 0) status = PaymentStatus.PENDING;
        else if (paidAmount.compareTo(total) >= 0) status = PaymentStatus.PAID;
        else status = PaymentStatus.PARTIALLY_PAID;
    }
}
