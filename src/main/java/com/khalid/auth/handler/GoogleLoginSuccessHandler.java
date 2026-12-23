package com.khalid.auth.handler;

import com.khalid.auth.AuthProperties;
import com.khalid.auth.dto.GoogleProfile;
import com.khalid.auth.dto.LoginResult;
import com.khalid.auth.service.EmailNotVerifiedException;
import com.khalid.auth.service.LoginService;
import com.khalid.auth.service.RefreshCookies;
import com.khalid.user.service.EmailAlreadyRegisteredException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

@Component
public class GoogleLoginSuccessHandler implements AuthenticationSuccessHandler {

    private static final Logger log = LoggerFactory.getLogger(GoogleLoginSuccessHandler.class);

    private final LoginService loginService;
    private final RefreshCookies cookies;
    private final AuthProperties props;

    public GoogleLoginSuccessHandler(LoginService loginService, RefreshCookies cookies, AuthProperties props) {
        this.loginService = loginService;
        this.cookies = cookies;
        this.props = props;
    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
            Authentication authentication) throws IOException {
        try {
            OidcUser oidc = (OidcUser) authentication.getPrincipal();
            LoginResult result = loginService.loginWithGoogle(new GoogleProfile(
                    oidc.getSubject(), oidc.getEmail(), Boolean.TRUE.equals(oidc.getEmailVerified()),
                    oidc.getFullName(), oidc.getPicture()));
            response.addHeader(HttpHeaders.SET_COOKIE, cookies.create(result.refreshToken().rawToken()));
            response.sendRedirect(props.frontendUrl());
        } catch (EmailNotVerifiedException e) {
            redirectWithError(response, "email_not_verified");
        } catch (EmailAlreadyRegisteredException e) {
            redirectWithError(response, "account_conflict");
        } finally {
            discardLoginState(request);
        }
    }

    private void redirectWithError(HttpServletResponse response, String error) throws IOException {
        log.warn("Login com Google recusado: {}", error);
        response.sendRedirect(props.frontendOrigin() + "/login?error=" + error);
    }

    private static void discardLoginState(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        SecurityContextHolder.clearContext();
    }
}
