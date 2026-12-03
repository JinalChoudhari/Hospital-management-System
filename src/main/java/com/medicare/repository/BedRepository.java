package com.medicare.repository;

import com.medicare.entity.*;
import com.medicare.enums.*;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.time.*;
import java.util.*;

public interface BedRepository extends JpaRepository<Bed, Long> {
    long countByStatus(BedStatus status);
    List<Bed> findByStatusOrderByRoomRoomNumberAscBedNumberAsc(BedStatus status);
    boolean existsByRoomIdAndBedNumberIgnoreCase(Long roomId, String bedNumber);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from Bed b where b.id = :id")
    Optional<Bed> findByIdForUpdate(@Param("id") Long id);
}
