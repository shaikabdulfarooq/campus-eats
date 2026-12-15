package com.campuseats.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public class InsufficientStockException extends ResponseStatusException {

    public InsufficientStockException(String productName, int requested, int available) {
        super(HttpStatus.BAD_REQUEST,
                "Insufficient stock for '" + productName + "': requested " + requested + ", available " + available);
    }
}
