package com.yassirrijali.bankingbackend.services;

import java.math.BigDecimal;
import com.yassirrijali.bankingbackend.dto.*;

import java.util.List;

public interface BankAccountService {
    CustomerDTO saveCustomer(CustomerDTO customerDTO);
    CustomerDTO getCustomer(Long customerId);
    List<CustomerDTO> listCustomers();
    List<CustomerDTO> searchCustomers(String keyword);
    void deleteCustomer(Long customerId);

    CurrentBankAccountDTO saveCurrentBankAccount(BigDecimal initialBalance, BigDecimal overDraft, Long customerId);
    SavingBankAccountDTO saveSavingBankAccount(BigDecimal initialBalance, double interestRate, Long customerId);
    List<BankAccountDTO> bankAccountList();

    BankAccountDTO getBankAccount(String accountId);
    void debit(String accountId, BigDecimal amount, String description);
    void credit(String accountId, BigDecimal amount, String description);
    void transfer(String accountSource, String accountDestination, BigDecimal amount, String description);

    List<AccountOperationDTO> accountHistory(String accountId);
}