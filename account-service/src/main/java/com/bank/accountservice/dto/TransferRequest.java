package com.bank.accountservice.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class TransferRequest {
    private String userName;
    private String fromAccount;
    private String fromUser;
    private String toAccount;
    private String toUser;
    private Double amount;
}
