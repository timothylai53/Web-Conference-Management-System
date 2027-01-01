package com.webcrafters.confease_backend.model;

import java.io.Serializable;
import java.util.Objects;

public class ReviewScoreId implements Serializable {
    private Long review_id;
    private Integer criterion_id;

    // Default constructor
    public ReviewScoreId() {}

    // Getters and Setters
    public Long getReview_id() { return review_id; }
    public void setReview_id(Long review_id) { this.review_id = review_id; }

    public Integer getCriterion_id() { return criterion_id; }
    public void setCriterion_id(Integer criterion_id) { this.criterion_id = criterion_id; }

    // JPA compares composite keys with these
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ReviewScoreId that)) return false;
        return Objects.equals(review_id, that.review_id) && Objects.equals(criterion_id, that.criterion_id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(review_id, criterion_id);
    }
}
