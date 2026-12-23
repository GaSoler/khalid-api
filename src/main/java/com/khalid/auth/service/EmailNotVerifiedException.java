package com.khalid.auth.service;

import com.khalid.common.error.ForbiddenException;

public class EmailNotVerifiedException extends ForbiddenException {

    public EmailNotVerifiedException() {
        super("O e-mail da conta Google não está verificado.");
    }
}
