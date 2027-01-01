package com.yassirrijali.bankingbackend.dto;

import java.math.BigDecimal;
import lombok.Data;
import java.util.Date;

@Data
public class CurrentBankAccountDTO {
    private String id;
    private BigDecimal balance;
    private Date createdAt;
    private String status;
    private CustomerDTO customer;
    private BigDecimal overDraft;
}