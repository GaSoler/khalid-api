package com.khalid.auth.service;

import com.khalid.auth.AuthProperties;
import com.khalid.auth.dto.GoogleProfile;
import com.khalid.auth.dto.IssuedRefreshToken;
import com.khalid.auth.dto.LoginResult;
import com.khalid.user.domain.AuthProvider;
import com.khalid.user.domain.Role;
import com.khalid.user.domain.User;
import com.khalid.user.service.UserService;
import java.util.EnumSet;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class LoginService {

    private final UserService users;
    private final RefreshTokenService refreshTokens;
    private final AuthProperties props;

    public LoginService(UserService users, RefreshTokenService refreshTokens, AuthProperties props) {
        this.users = users;
        this.refreshTokens = refreshTokens;
        this.props = props;
    }

    @Transactional
    public LoginResult loginWithGoogle(GoogleProfile profile) {
        if (!profile.emailVerified() || !StringUtils.hasText(profile.email())) {
            throw new EmailNotVerifiedException();
        }
        Set<Role> initialRoles = isBootstrapAdmin(profile.email())
                ? EnumSet.of(Role.BARBER, Role.ADMIN)
                : EnumSet.of(Role.CUSTOMER);
        String fullName = StringUtils.hasText(profile.fullName())
                ? profile.fullName()
                : profile.email().substring(0, profile.email().indexOf('@'));

        User user = users.findOrCreate(AuthProvider.GOOGLE, profile.subject(), profile.email(),
                fullName, profile.avatarUrl(), initialRoles);
        IssuedRefreshToken refreshToken = refreshTokens.issue(user.getId());
        return new LoginResult(user.getId(), refreshToken);
    }

    private boolean isBootstrapAdmin(String email) {
        String bootstrap = props.bootstrapAdminEmail();
        return StringUtils.hasText(bootstrap) && bootstrap.strip().equalsIgnoreCase(email.strip());
    }
}
