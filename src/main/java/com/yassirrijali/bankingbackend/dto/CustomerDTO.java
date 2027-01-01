package com.yassirrijali.bankingbackend.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CustomerDTO {
    private Long id;
    @NotBlank
    @Size(min = 4, max = 100)
    private String name;
    @NotBlank
    @Email
    private String email;
}