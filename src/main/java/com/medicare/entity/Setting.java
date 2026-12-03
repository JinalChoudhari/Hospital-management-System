package com.medicare.entity;

import com.medicare.enums.*;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;

@Entity
@Table(name = "settings")
@Getter @Setter
public class Setting {
    @Id
    @Column(name = "setting_key", length = 80)
    private String key;

    @Column(name = "setting_value", length = 300)
    private String value;

    public Setting() {}
    public Setting(String key, String value) { this.key = key; this.value = value; }
}
