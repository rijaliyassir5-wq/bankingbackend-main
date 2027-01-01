package com.yassirrijali.bankingbackend;

import com.yassirrijali.bankingbackend.dto.CustomerDTO;
import com.yassirrijali.bankingbackend.services.BankAccountService;
import lombok.AllArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/** Invented customers and accounts, so that the app is not empty when it runs on a developer's machine. */
@Component
@Profile("local")
@AllArgsConstructor
public class DemoData implements CommandLineRunner {
    private BankAccountService bank;

    @Override
    public void run(String... args) {
        if (!bank.listCustomers().isEmpty()) {
            return;
        }
        for (String name : new String[]{"Amina Demo", "Karim Demo", "Salma Demo"}) {
            CustomerDTO customer = new CustomerDTO();
            customer.setName(name);
            customer.setEmail(name.toLowerCase().replace(' ', '.') + "@example.com");
            Long id = bank.saveCustomer(customer).getId();

            String current = bank.saveCurrentBankAccount(new BigDecimal("5000"), new BigDecimal("1000"), id).getId();
            String saving = bank.saveSavingBankAccount(new BigDecimal("20000"), 2.5, id).getId();
            bank.credit(current, new BigDecimal("1250.50"), "Salary");
            bank.transfer(current, saving, new BigDecimal("300"), "Monthly savings");
        }
    }
}
