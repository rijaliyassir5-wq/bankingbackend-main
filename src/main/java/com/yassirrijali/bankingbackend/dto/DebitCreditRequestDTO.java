package com.yassirrijali.bankingbackend.dto;

import java.math.BigDecimal;
import lombok.Data;

@Data
public class DebitCreditRequestDTO {
    private String accountId;
    private BigDecimal amount;
    private String description;
}