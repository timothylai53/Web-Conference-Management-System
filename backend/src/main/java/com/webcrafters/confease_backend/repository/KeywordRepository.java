package com.webcrafters.confease_backend.repository;

import com.webcrafters.confease_backend.model.Keyword;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface KeywordRepository extends JpaRepository<Keyword, Integer> {
    @Query("SELECT k FROM Keyword k WHERE LOWER(k.keyword) = LOWER(:keyword)")
    Optional<Keyword> findByKeywordIgnoreCase(@Param("keyword") String keyword);
}
