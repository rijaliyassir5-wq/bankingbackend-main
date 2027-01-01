package com.yassirrijali.bankingbackend.dto;

import java.math.BigDecimal;
import lombok.Data;

@Data
public class TransferRequestDTO {
    private String accountSource;
    private String accountDestination;
    private BigDecimal amount;
    private String description;
}