package com.medicare.repository;

import com.medicare.entity.*;
import com.medicare.enums.*;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.time.*;
import java.util.*;

public interface PrescriptionItemRepository extends JpaRepository<PrescriptionItem, Long> {
    long countByDispensedFalseAndMedicineIsNotNull();
}
