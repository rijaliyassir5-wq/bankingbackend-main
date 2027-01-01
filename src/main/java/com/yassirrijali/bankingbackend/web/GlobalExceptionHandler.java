package com.yassirrijali.bankingbackend.web;

import com.yassirrijali.bankingbackend.exceptions.BalanceNotSufficientException;
import com.yassirrijali.bankingbackend.exceptions.BankAccountNotFoundException;
import com.yassirrijali.bankingbackend.exceptions.CustomerHasAccountsException;
import com.yassirrijali.bankingbackend.exceptions.CustomerNotFoundException;
import com.yassirrijali.bankingbackend.exceptions.InvalidOperationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler({BankAccountNotFoundException.class, CustomerNotFoundException.class})
    public ProblemDetail handleNotFound(RuntimeException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler({BalanceNotSufficientException.class, InvalidOperationException.class})
    public ProblemDetail handleRefusedOperation(RuntimeException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
    }

    @ExceptionHandler(CustomerHasAccountsException.class)
    public ProblemDetail handleConflict(CustomerHasAccountsException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
    }
}
