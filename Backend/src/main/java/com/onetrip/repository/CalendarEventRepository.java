package com.onetrip.repository;

import com.onetrip.model.CalendarEvent;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface CalendarEventRepository extends JpaRepository<CalendarEvent, UUID> {

    /** Always scoped to one trip so events can never be read across trip boundaries. */
    Page<CalendarEvent> findByTripId(UUID tripId, Pageable pageable);
}
