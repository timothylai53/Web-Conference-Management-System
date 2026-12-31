package com.webcrafters.confease_backend.repository;

import com.webcrafters.confease_backend.model.Discussion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface DiscussionRepository extends JpaRepository<Discussion, Long> {

    /** A paper's discussion thread, oldest message first. */
    @Query("SELECT d FROM Discussion d WHERE d.paper_id = :paperId ORDER BY d.posted_at, d.discussion_id")
    List<Discussion> findByPaperId(@Param("paperId") Long paperId);
}
