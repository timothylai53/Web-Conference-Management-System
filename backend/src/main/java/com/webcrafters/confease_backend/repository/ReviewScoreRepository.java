package com.webcrafters.confease_backend.repository;

import com.webcrafters.confease_backend.model.ReviewScore;
import com.webcrafters.confease_backend.model.ReviewScoreId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface ReviewScoreRepository extends JpaRepository<ReviewScore, ReviewScoreId> {

    @Modifying
    @Query("DELETE FROM ReviewScore rs WHERE rs.review_id = :reviewId")
    void deleteByReviewId(@Param("reviewId") Long reviewId);
}
