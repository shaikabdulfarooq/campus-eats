package com.campuseats.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public class InvalidOrderTransitionException extends ResponseStatusException {

    public InvalidOrderTransitionException(String message) {
        super(HttpStatus.BAD_REQUEST, message);
    }
}
