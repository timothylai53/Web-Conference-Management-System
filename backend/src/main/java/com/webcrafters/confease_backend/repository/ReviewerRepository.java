package com.webcrafters.confease_backend.repository;

import com.webcrafters.confease_backend.model.Reviewer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ReviewerRepository extends JpaRepository<Reviewer, Long> {

    @Query("SELECT r FROM Reviewer r WHERE r.user_id = :userId")
    Optional<Reviewer> findByUserId(@Param("userId") Long userId);
}
