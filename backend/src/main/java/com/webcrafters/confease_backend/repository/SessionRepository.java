package com.webcrafters.confease_backend.repository;

import com.webcrafters.confease_backend.model.Session;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.util.List;

@Repository
public interface SessionRepository extends JpaRepository<Session, Long> {

    /** Sessions in this room whose time overlaps [start, end); excludeId leaves out the session being moved. */
    @Query("SELECT s FROM Session s WHERE s.room_id = :roomId AND s.start_time < :end AND s.end_time > :start"
            + " AND (:excludeId IS NULL OR s.session_id <> :excludeId)")
    List<Session> findOverlapping(@Param("roomId") Long roomId, @Param("start") Timestamp start,
                                  @Param("end") Timestamp end, @Param("excludeId") Long excludeId);

    @Query("SELECT COUNT(s) FROM Session s WHERE s.room_id = :roomId")
    long countByRoom(@Param("roomId") Long roomId);
}
