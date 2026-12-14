package com.sallesport.payment.paydunya;

public class PayDunyaException extends Exception {

    public PayDunyaException(String message) {
        super(message);
    }

    public PayDunyaException(String message, Throwable cause) {
        super(message, cause);
    }
}
