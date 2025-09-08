package com.bank.common.event;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Date;
import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class TransferEvent {
    private String type;
    private String fromAccount;
    private String fromUser;
    private String toAccount;
    private String toUser;
    private Double amount;
    private Date createdAt;
    private String userName;
}
