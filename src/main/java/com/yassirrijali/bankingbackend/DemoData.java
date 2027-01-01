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
        open("Amina Demo", "5000", "20000", "1250.50", "300");
        open("Karim Demo", "820.75", "4500", "640", "150");
        open("Salma Demo", "12300", "38000", "2100", "950");
    }

    private void open(String name, String currentBalance, String savings, String salary, String saved) {
        CustomerDTO customer = new CustomerDTO();
        customer.setName(name);
        customer.setEmail(name.toLowerCase().replace(' ', '.') + "@example.com");
        Long id = bank.saveCustomer(customer).getId();

        String current = bank.saveCurrentBankAccount(new BigDecimal(currentBalance), new BigDecimal("1000"), id).getId();
        String saving = bank.saveSavingBankAccount(new BigDecimal(savings), 2.5, id).getId();
        bank.credit(current, new BigDecimal(salary), "Salaire");
        bank.transfer(current, saving, new BigDecimal(saved), "Épargne du mois");
    }
}
