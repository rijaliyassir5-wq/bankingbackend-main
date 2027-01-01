package com.yassirrijali.bankingbackend.exceptions;

public class CustomerHasAccountsException extends RuntimeException {
    public CustomerHasAccountsException(String message) {
        super(message);
    }
}
