package com.medicare.entity;

import com.medicare.enums.*;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;

@Entity
@Table(name = "lab_results")
@Getter @Setter
public class LabResult {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(optional = false) @JoinColumn(name = "request_id", unique = true)
    private LabRequest request;

    @Column(length = 3000)
    private String resultText;

    @Column(length = 200)
    private String attachmentName;

    @Column(length = 300)
    private String attachmentPath;

    private LocalDateTime completedAt = LocalDateTime.now();

    @Column(length = 120)
    private String enteredBy;

    @ManyToOne @JoinColumn(name = "reviewed_by_id")
    private Doctor reviewedBy;

    private LocalDateTime reviewedAt;

    public boolean isReviewed() { return reviewedAt != null; }
}
