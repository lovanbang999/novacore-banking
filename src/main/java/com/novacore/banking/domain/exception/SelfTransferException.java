package com.novacore.banking.domain.exception;

public class SelfTransferException extends RuntimeException {
    public SelfTransferException(String accountNumber) {
        super("Cannot transfer funds to the same account: " + accountNumber);
    }
}
