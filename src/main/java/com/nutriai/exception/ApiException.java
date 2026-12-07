package com.nutriai.exception;

/** Eroare "prietenoasa" aruncata de clientii API (mesajul poate fi afisat direct utilizatorului). */
public class ApiException extends Exception {

    public ApiException(String message) {
        super(message);
    }

    public ApiException(String message, Throwable cause) {
        super(message, cause);
    }
}
