package com.khalid.user.service;

import com.khalid.common.error.ConflictException;

public class EmailAlreadyRegisteredException extends ConflictException {

    public EmailAlreadyRegisteredException() {
        super("Já existe uma conta com este e-mail.");
    }
}
