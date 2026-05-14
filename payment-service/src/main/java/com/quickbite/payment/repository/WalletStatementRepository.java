package com.quickbite.payment.repository;

import com.quickbite.payment.entity.WalletStatement;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface WalletStatementRepository extends JpaRepository<WalletStatement, Integer> {

    List<WalletStatement> findByWallet_WalletIdOrderByCreatedAtDesc(Integer walletId);
}