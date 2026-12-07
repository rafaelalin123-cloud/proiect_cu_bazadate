package com.nutriai.exception;

/** Eroare la accesul la baza de date. */
public class StorageException extends Exception {

    public StorageException(String message, Throwable cause) {
        super(message, cause);
    }
}
