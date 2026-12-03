package com.medicare.entity;

import com.medicare.enums.*;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;

@Entity
@Table(name = "rooms")
@Getter @Setter
public class Room {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 20)
    private String roomNumber;

    @Column(length = 60)
    private String ward;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RoomType type = RoomType.GENERAL;

    @Column(precision = 12, scale = 2, nullable = false)
    private BigDecimal dailyRate = BigDecimal.ZERO;

    @OneToMany(mappedBy = "room")
    @OrderBy("bedNumber ASC")
    private List<Bed> beds = new ArrayList<>();
}
