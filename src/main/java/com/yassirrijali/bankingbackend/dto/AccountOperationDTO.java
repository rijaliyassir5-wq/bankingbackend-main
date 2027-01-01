package com.yassirrijali.bankingbackend.dto;

import java.math.BigDecimal;
import lombok.Data;
import java.util.Date;

@Data
public class AccountOperationDTO {
    private Long id;
    private Date operationDate;
    private BigDecimal amount;
    private String type;
    private String description;
}