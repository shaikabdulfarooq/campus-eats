package com.campuseats.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public class CartItemStaleException extends ResponseStatusException {

    public CartItemStaleException(String message) {
        super(HttpStatus.BAD_REQUEST, message);
    }
}
