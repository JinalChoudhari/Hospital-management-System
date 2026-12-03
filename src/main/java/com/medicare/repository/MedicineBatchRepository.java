package com.medicare.repository;

import com.medicare.entity.*;
import com.medicare.enums.*;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.time.*;
import java.util.*;

public interface MedicineBatchRepository extends JpaRepository<MedicineBatch, Long> {
    List<MedicineBatch> findByMedicineIdOrderByExpiryDateAsc(Long medicineId);

    /** Non-expired batches with stock, earliest expiry first (FEFO). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from MedicineBatch b where b.medicine.id = :medicineId and b.quantity > 0 and b.expiryDate >= :today order by b.expiryDate asc")
    List<MedicineBatch> findDispensable(@Param("medicineId") Long medicineId, @Param("today") LocalDate today);

    List<MedicineBatch> findByQuantityGreaterThanAndExpiryDateLessThanEqualOrderByExpiryDateAsc(int quantity, LocalDate date);
}
