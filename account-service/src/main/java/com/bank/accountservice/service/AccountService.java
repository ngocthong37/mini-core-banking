package com.bank.accountservice.service;

import com.bank.accountservice.dto.*;
import com.bank.accountservice.entity.Account;
import com.bank.accountservice.repository.AccountRepository;
import com.bank.accountservice.repository.httpclient.UserClient;
import com.bank.common.event.TransactionEvent;
import com.bank.common.event.TransferEvent;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.AllArgsConstructor;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Date;
import java.util.List;
import java.util.UUID;

@Service
@AllArgsConstructor
public class AccountService {
    private final AccountRepository accountRepository;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;
    private final UserClient userClient;

    public Account createAccount(CreateAccountRequest request) {
        Account account = new Account();
        account.setUserId(request.getUserId());
        account.setAccountType(request.getAccountType());
        account.setBalance(0.0);
        account.setIsActive(true);
        account.setCreatedAt(new Date());
        account.setAccountNumber("AC" + System.currentTimeMillis());
        return accountRepository.save(account);
    }

    public Account deposit(TransactionRequest request) {
        Account acc = accountRepository.findByAccountNumber(request.getAccountNumber()).orElseThrow();
        acc.setBalance(acc.getBalance() + request.getAmount());
        UserResponse userResponse = userClient.getUserProfile(acc.getUserId()).getResult();
        TransactionEvent event = new TransactionEvent(
                UUID.randomUUID().toString(), "DEPOSIT", request.getAccountNumber(), request.getAmount(), LocalDateTime.now(), userResponse.getUsername()
        );

        try {
            String message = objectMapper.writeValueAsString(event);
            kafkaTemplate.send("transaction-events", message);
        } catch (JsonProcessingException e) {
            throw new RuntimeException(e);
        }

        return accountRepository.save(acc);
    }

    public Account withdraw(TransactionRequest request) {
        Account acc = accountRepository.findByAccountNumber(request.getAccountNumber()).orElseThrow();
        if (acc.getBalance() < request.getAmount()) {
            throw new RuntimeException("Insufficient balance");
        }
        acc.setBalance(acc.getBalance() - request.getAmount());

        UserResponse userResponse = userClient.getUserProfile(acc.getUserId()).getResult();

        TransactionEvent event = new TransactionEvent(
                UUID.randomUUID().toString(), "WITHDRAW", request.getAccountNumber(), request.getAmount(), LocalDateTime.now(),
                userResponse.getUsername()
        );

        try {
            String message = objectMapper.writeValueAsString(event);
            kafkaTemplate.send("transaction-events", message);
        } catch (JsonProcessingException e) {
            throw new RuntimeException(e);
        }
        return accountRepository.save(acc);
    }

    @Transactional
    public void transfer(TransferRequest request) {
        Account from = accountRepository.findByAccountNumber(request.getFromAccount()).orElseThrow();
        Account to = accountRepository.findByAccountNumber(request.getToAccount()).orElseThrow();
        if (from.getBalance() < request.getAmount()) {
            throw new RuntimeException("Insufficient balance");
        }
        from.setBalance(from.getBalance() - request.getAmount());
        to.setBalance(to.getBalance() + request.getAmount());
        UserResponse fromUserResponse = userClient.getUserProfile(from.getUserId()).getResult();
        UserResponse toUserResponse = userClient.getUserProfile(to.getUserId()).getResult();
        accountRepository.save(from);
        accountRepository.save(to);
        request.setFromUser(fromUserResponse.getUsername());
        request.setToUser(toUserResponse.getUsername());
        handleTransfer(request);
    }

    public AccountResponse getAccount(Long id) {
        AccountResponse accountResponse = new AccountResponse();
        Account account = accountRepository.findById(id).orElseThrow();
        accountResponse.setId(account.getId());
        accountResponse.setAccountNumber(account.getAccountNumber());
        accountResponse.setBalance(account.getBalance());
        accountResponse.setAccountType(account.getAccountType());
        accountResponse.setCreatedAt(account.getCreatedAt());
        UserResponse userResponse = userClient.getUserProfile(account.getUserId()).getResult();
        accountResponse.setUserName(userResponse.getUsername());
        return accountResponse;
    }

    public List<AccountResponse> getAccountsByCustomer(UUID customerId) {
        List<Account> accounts = accountRepository.findByUserId(customerId);
        return accounts.stream()
                .map(
                        acc -> {
                            UserResponse userResponse = userClient.getUserProfile(acc.getUserId()).getResult();
                            return AccountResponse.builder()
                                    .id(acc.getId())
                                    .accountNumber(acc.getAccountNumber())
                                    .balance(acc.getBalance())
                                    .accountType(acc.getAccountType())
                                    .isActive(acc.getIsActive())
                                    .createdAt(acc.getCreatedAt())
                                    .userName(userResponse.getUsername())
                                    .build();
                        }
                ).toList();
    }

    public void handleTransfer(TransferRequest request) {
        TransferEvent event = new TransferEvent("TRANSFER", request.getFromAccount(), request.getFromUser(), request.getToAccount(), request.getToUser(), request.getAmount(), new Date(), request.getUserName());
        try {
            String message = objectMapper.writeValueAsString(event);
            kafkaTemplate.send("transfer-events", message);

        } catch (JsonProcessingException e) {
            throw new RuntimeException(e);
        }
    }

    public List<AccountResponse> getAllAccount() {
        List<Account> accounts = accountRepository.findAll();
        return accounts.stream()
                .map(
                        acc -> {
                            UserResponse userResponse = userClient.getUserProfile(acc.getUserId()).getResult();
                            return AccountResponse.builder()
                                    .id(acc.getId())
                                    .accountNumber(acc.getAccountNumber())
                                    .balance(acc.getBalance())
                                    .accountType(acc.getAccountType())
                                    .isActive(acc.getIsActive())
                                    .createdAt(acc.getCreatedAt())
                                    .userId(acc.getUserId())
                                    .userName(userResponse.getUsername())
                                    .build();
                        }
                ).toList();
    }
}
