package com.yassirrijali.bankingbackend.services.impl;

import com.yassirrijali.bankingbackend.exceptions.CustomerHasAccountsException;
import com.yassirrijali.bankingbackend.exceptions.InvalidOperationException;
import java.math.BigDecimal;
import com.yassirrijali.bankingbackend.dto.*;
import com.yassirrijali.bankingbackend.entities.*;
import com.yassirrijali.bankingbackend.exceptions.BalanceNotSufficientException;
import com.yassirrijali.bankingbackend.exceptions.BankAccountNotFoundException;
import com.yassirrijali.bankingbackend.exceptions.CustomerNotFoundException;
import com.yassirrijali.bankingbackend.repositories.AccountOperationRepository;
import com.yassirrijali.bankingbackend.repositories.BankAccountRepository;
import com.yassirrijali.bankingbackend.repositories.CustomerRepository;
import com.yassirrijali.bankingbackend.services.BankAccountService;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Date;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
@Transactional
@AllArgsConstructor
@Slf4j
public class BankAccountServiceImpl implements BankAccountService {
    private CustomerRepository customerRepository;
    private BankAccountRepository bankAccountRepository;
    private AccountOperationRepository accountOperationRepository;

    // ---- Customers ----
    @Override
    public CustomerDTO saveCustomer(CustomerDTO customerDTO) {
        log.info("Saving new Customer");
        Customer customer = new Customer();
        customer.setName(customerDTO.getName());
        customer.setEmail(customerDTO.getEmail());
        Customer savedCustomer = customerRepository.save(customer);
        return convertToCustomerDTO(savedCustomer);
    }

    @Override
    public CustomerDTO getCustomer(Long customerId) {
        Customer customer = customerRepository.findById(customerId)
                .orElseThrow(() -> new CustomerNotFoundException("Client introuvable"));
        return convertToCustomerDTO(customer);
    }

    @Override
    public List<CustomerDTO> listCustomers() {
        return customerRepository.findAll().stream()
                .map(this::convertToCustomerDTO)
                .collect(Collectors.toList());
    }

    @Override
    public List<CustomerDTO> searchCustomers(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return listCustomers();
        }
        return customerRepository.searchCustomer("%" + keyword + "%").stream()
                .map(this::convertToCustomerDTO)
                .collect(Collectors.toList());
    }

    @Override
    public void deleteCustomer(Long customerId) {
        Customer customer = customerRepository.findById(customerId)
                .orElseThrow(() -> new CustomerNotFoundException("Client introuvable"));
        if (bankAccountRepository.existsByCustomerId(customerId)) {
            throw new CustomerHasAccountsException("Ce client possède encore des comptes et ne peut pas être supprimé");
        }
        customerRepository.delete(customer);
    }

    // ---- Bank Accounts ----
    @Override
    public CurrentBankAccountDTO saveCurrentBankAccount(BigDecimal initialBalance, BigDecimal overDraft, Long customerId) {
        requireNotNegative(initialBalance, "Le solde initial");
        requireNotNegative(overDraft, "Le découvert");
        Customer customer = customerRepository.findById(customerId)
                .orElseThrow(() -> new CustomerNotFoundException("Client introuvable"));
        CurrentAccount currentAccount = new CurrentAccount();
        currentAccount.setId(UUID.randomUUID().toString());
        currentAccount.setCreatedAt(new Date());
        currentAccount.setBalance(initialBalance);
        currentAccount.setOverDraft(overDraft);
        currentAccount.setStatus(AccountStatus.CREATED);
        currentAccount.setCustomer(customer);
        CurrentAccount saved = bankAccountRepository.save(currentAccount);
        return convertToCurrentDTO(saved);
    }

    @Override
    public SavingBankAccountDTO saveSavingBankAccount(BigDecimal initialBalance, double interestRate, Long customerId) {
        requireNotNegative(initialBalance, "Le solde initial");
        if (!(interestRate >= 0)) {
            throw new InvalidOperationException("Le taux d'intérêt ne peut pas être négatif");
        }
        Customer customer = customerRepository.findById(customerId)
                .orElseThrow(() -> new CustomerNotFoundException("Client introuvable"));
        SavingAccount savingAccount = new SavingAccount();
        savingAccount.setId(UUID.randomUUID().toString());
        savingAccount.setCreatedAt(new Date());
        savingAccount.setBalance(initialBalance);
        savingAccount.setInterestRate(interestRate);
        savingAccount.setStatus(AccountStatus.CREATED);
        savingAccount.setCustomer(customer);
        SavingAccount saved = bankAccountRepository.save(savingAccount);
        return convertToSavingDTO(saved);
    }

    @Override
    public List<BankAccountDTO> bankAccountList() {
        return bankAccountRepository.findAll().stream()
                .map(this::convertToBankAccountDTO)
                .collect(Collectors.toList());
    }

    @Override
    public BankAccountDTO getBankAccount(String accountId) {
        BankAccount bankAccount = bankAccountRepository.findById(accountId)
                .orElseThrow(() -> new BankAccountNotFoundException("Compte introuvable"));
        return convertToBankAccountDTO(bankAccount);
    }

    // ---- Operations ----
    @Override
    public void debit(String accountId, BigDecimal amount, String description) {
        requireAmount(amount);
        requireShort(description);
        BankAccount account = lockAccount(accountId);
        BigDecimal available = account.getBalance();
        if (account instanceof CurrentAccount current) {
            available = available.add(current.getOverDraft());
        }
        if (available.compareTo(amount) < 0) {
            throw new BalanceNotSufficientException("Solde insuffisant");
        }
        recordOperation(account, OperationType.DEBIT, amount, description);
        account.setBalance(account.getBalance().subtract(amount));
    }

    @Override
    public void credit(String accountId, BigDecimal amount, String description) {
        requireAmount(amount);
        requireShort(description);
        BankAccount account = lockAccount(accountId);
        recordOperation(account, OperationType.CREDIT, amount, description);
        account.setBalance(account.getBalance().add(amount));
    }

    @Override
    public void transfer(String accountSource, String accountDestination, BigDecimal amount, String description) {
        requireAmount(amount);
        requireShort(description);
        if (accountSource == null || accountDestination == null) {
            throw new InvalidOperationException("Les deux comptes sont obligatoires");
        }
        if (accountSource.equals(accountDestination)) {
            throw new InvalidOperationException("Les deux comptes doivent être différents");
        }
        // Always lock in the same order, so that A -> B and B -> A cannot wait for each other.
        Stream.of(accountSource, accountDestination).sorted().forEach(this::lockAccount);
        String sender = lockAccount(accountSource).getCustomer().getName();
        String receiver = lockAccount(accountDestination).getCustomer().getName();

        String note = description == null || description.isBlank() ? "" : " : " + description;
        debit(accountSource, amount, "Virement vers " + receiver + note);
        credit(accountDestination, amount, "Virement de " + sender + note);
    }

    private BankAccount lockAccount(String accountId) {
        return bankAccountRepository.findByIdForUpdate(accountId)
                .orElseThrow(() -> new BankAccountNotFoundException("Compte introuvable"));
    }

    private void recordOperation(BankAccount account, OperationType type, BigDecimal amount, String description) {
        AccountOperation operation = new AccountOperation();
        operation.setOperationDate(new Date());
        operation.setAmount(amount);
        operation.setType(type);
        operation.setBankAccount(account);
        operation.setDescription(description);
        accountOperationRepository.save(operation);
    }

    private static void requireAmount(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            throw new InvalidOperationException("Le montant doit être supérieur à zéro");
        }
        requireCents(amount, "Le montant");
    }

    private static void requireShort(String description) {
        if (description != null && description.length() > 255) {
            throw new InvalidOperationException("La description ne peut pas dépasser 255 caractères");
        }
    }

    private static void requireNotNegative(BigDecimal value, String name) {
        if (value.signum() < 0) {
            throw new InvalidOperationException(name + " ne peut pas être négatif");
        }
        requireCents(value, name);
    }

    private static void requireCents(BigDecimal value, String name) {
        if (value.stripTrailingZeros().scale() > 2) {
            throw new InvalidOperationException(name + " ne peut pas avoir plus de deux décimales");
        }
    }

    @Override
    public List<AccountOperationDTO> accountHistory(String accountId) {
        if (!bankAccountRepository.existsById(accountId)) {
            throw new BankAccountNotFoundException("Compte introuvable");
        }
        return accountOperationRepository.findByBankAccountId(accountId).stream()
                .map(op -> {
                    AccountOperationDTO dto = new AccountOperationDTO();
                    dto.setId(op.getId());
                    dto.setOperationDate(op.getOperationDate());
                    dto.setAmount(op.getAmount());
                    dto.setType(op.getType().name());
                    dto.setDescription(op.getDescription());
                    return dto;
                }).collect(Collectors.toList());
    }

    // --- Méthodes de conversion ---
    private CustomerDTO convertToCustomerDTO(Customer customer) {
        CustomerDTO dto = new CustomerDTO();
        dto.setId(customer.getId());
        dto.setName(customer.getName());
        dto.setEmail(customer.getEmail());
        return dto;
    }

    private CurrentBankAccountDTO convertToCurrentDTO(CurrentAccount account) {
        CurrentBankAccountDTO dto = new CurrentBankAccountDTO();
        dto.setId(account.getId());
        dto.setBalance(account.getBalance());
        dto.setCreatedAt(account.getCreatedAt());
        dto.setStatus(account.getStatus().name());
        dto.setCustomer(convertToCustomerDTO(account.getCustomer()));
        dto.setOverDraft(account.getOverDraft());
        return dto;
    }

    private SavingBankAccountDTO convertToSavingDTO(SavingAccount account) {
        SavingBankAccountDTO dto = new SavingBankAccountDTO();
        dto.setId(account.getId());
        dto.setBalance(account.getBalance());
        dto.setCreatedAt(account.getCreatedAt());
        dto.setStatus(account.getStatus().name());
        dto.setCustomer(convertToCustomerDTO(account.getCustomer()));
        dto.setInterestRate(account.getInterestRate());
        return dto;
    }

    private BankAccountDTO convertToBankAccountDTO(BankAccount account) {
        BankAccountDTO dto = new BankAccountDTO();
        dto.setId(account.getId());
        dto.setBalance(account.getBalance());
        dto.setCreatedAt(account.getCreatedAt());
        dto.setStatus(account.getStatus().name());
        dto.setCustomer(convertToCustomerDTO(account.getCustomer()));
        if (account instanceof CurrentAccount) {
            dto.setType("CurrentAccount");
            dto.setOverDraft(((CurrentAccount) account).getOverDraft());
        } else if (account instanceof SavingAccount) {
            dto.setType("SavingAccount");
            dto.setInterestRate(((SavingAccount) account).getInterestRate());
        }
        return dto;
    }
}