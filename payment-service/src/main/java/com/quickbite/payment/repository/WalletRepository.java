package com.quickbite.payment.repository;

import com.quickbite.payment.entity.Wallet;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface WalletRepository extends JpaRepository<Wallet, Integer> {

    Optional<Wallet> findByCustomerId(Integer customerId);

    boolean existsByCustomerId(Integer customerId);
}