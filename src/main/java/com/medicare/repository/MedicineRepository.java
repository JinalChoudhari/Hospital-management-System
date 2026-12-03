package com.medicare.repository;

import com.medicare.entity.*;
import com.medicare.enums.*;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.time.*;
import java.util.*;

public interface MedicineRepository extends JpaRepository<Medicine, Long> {
    Optional<Medicine> findByNameIgnoreCase(String name);
    boolean existsByNameIgnoreCase(String name);
    List<Medicine> findByActiveTrueOrderByNameAsc();

    @Query("select m from Medicine m where (lower(m.name) like lower(concat('%', :q, '%')) or lower(m.category) like lower(concat('%', :q, '%')))")
    Page<Medicine> search(@Param("q") String q, Pageable pageable);
}
