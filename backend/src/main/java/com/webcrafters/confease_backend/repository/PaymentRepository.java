package com.webcrafters.confease_backend.repository;

import com.webcrafters.confease_backend.model.Payment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PaymentRepository extends JpaRepository<Payment, Long> {
    @Query("SELECT p FROM Payment p WHERE p.receipt_file = :filename")
    List<Payment> findByReceiptFile(@Param("filename") String filename);
}
