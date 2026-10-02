package com.rentbuild.payment;

import org.springframework.http.HttpStatus;

import com.rentbuild.exception.ApiException;

public class PaymentProviderException extends ApiException {

    public PaymentProviderException(HttpStatus status, String message) {
        super(status, message);
    }
}
