package com.webcrafters.confease_backend.repository;

import com.webcrafters.confease_backend.model.Schedule;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface ScheduleRepository extends JpaRepository<Schedule, Long> {

    @Query("SELECT COUNT(s) FROM Schedule s WHERE s.room_id = :roomId")
    long countByRoom(@Param("roomId") Long roomId);

    @Modifying
    @Query("DELETE FROM Schedule s WHERE s.session_id = :sessionId")
    void deleteBySessionId(@Param("sessionId") Long sessionId);
}
