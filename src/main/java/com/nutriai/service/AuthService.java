package com.nutriai.service;

import com.nutriai.db.UserRepository;
import com.nutriai.db.UserRepository.User;
import com.nutriai.exception.ApiException;
import com.nutriai.exception.StorageException;
import com.nutriai.model.Account;
import com.nutriai.security.PasswordHasher;

import java.util.Optional;
import java.util.regex.Pattern;

/** Inregistrare si autentificare utilizatori. */
public class AuthService {

    private static final Pattern USERNAME = Pattern.compile("[A-Za-z0-9_.-]{3,30}");
    // Hash folosit cand utilizatorul nu exista, ca timpul de raspuns sa nu dezvaluie daca numele exista.
    private static final String DUMMY_HASH = PasswordHasher.hash("parola-fictiva-pentru-egalizarea-timpului");

    private final UserRepository users;

    public AuthService(UserRepository users) {
        this.users = users;
    }

    public Account register(String username, String password) throws ApiException, StorageException {
        String name = username == null ? "" : username.trim();
        if (!USERNAME.matcher(name).matches()) {
            throw new ApiException("Numele de utilizator trebuie să aibă 3–30 de caractere "
                    + "(litere, cifre, _ . -), fără spații.");
        }
        if (password == null || password.length() < 6 || password.length() > 100) {
            throw new ApiException("Parola trebuie să aibă între 6 și 100 de caractere.");
        }
        Long id = users.create(name, PasswordHasher.hash(password));
        if (id == null) {
            throw new ApiException("Acest nume de utilizator este deja folosit.");
        }
        return new Account(id, name);
    }

    public Account login(String username, String password) throws ApiException, StorageException {
        String name = username == null ? "" : username.trim();
        String pass = password == null ? "" : password;
        Optional<User> found = users.findByUsername(name);
        if (found.isEmpty()) {
            PasswordHasher.verify(pass, DUMMY_HASH);
            throw new ApiException("Utilizator sau parolă incorectă.");
        }
        User user = found.get();
        if (!PasswordHasher.verify(pass, user.passwordHash())) {
            throw new ApiException("Utilizator sau parolă incorectă.");
        }
        return new Account(user.id(), user.username());
    }
}
