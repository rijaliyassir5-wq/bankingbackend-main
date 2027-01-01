package com.yassirrijali.bankingbackend.entities;

import jakarta.persistence.Column;
import java.math.BigDecimal;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Entity
@DiscriminatorValue("CA")
@Getter @Setter @NoArgsConstructor
public class CurrentAccount extends BankAccount {
    @Column(precision = 19, scale = 2)
    private BigDecimal overDraft;
}