package com.quickbite.payment.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * One row in a customer's wallet transaction history.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class WalletStatementResponse {

    private Integer statementId;
    private Integer walletId;

    /** CREDIT | DEBIT */
    private String  type;

    private Double  amount;
    private String  description;

    /** Running balance after this transaction */
    private Double  balanceAfter;

    private LocalDateTime createdAt;
}