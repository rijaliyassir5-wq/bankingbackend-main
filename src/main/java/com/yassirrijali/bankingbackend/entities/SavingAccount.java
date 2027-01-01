package com.yassirrijali.bankingbackend.entities;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Entity
@DiscriminatorValue("SA")
@Getter @Setter @NoArgsConstructor
public class SavingAccount extends BankAccount {
    private double interestRate;
}