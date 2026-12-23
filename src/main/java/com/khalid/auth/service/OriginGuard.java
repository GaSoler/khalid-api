package com.khalid.auth.service;

import com.khalid.auth.AuthProperties;
import com.khalid.common.error.ForbiddenException;
import org.springframework.stereotype.Component;

@Component
public class OriginGuard {

    private final String allowedOrigin;

    public OriginGuard(AuthProperties props) {
        this.allowedOrigin = props.frontendOrigin();
    }

    public void require(String originHeader) {
        if (originHeader == null || !originHeader.equals(allowedOrigin)) {
            throw new ForbiddenException("Origem não permitida.");
        }
    }
}
