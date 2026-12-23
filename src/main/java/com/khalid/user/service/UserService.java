package com.khalid.user.service;

import com.khalid.common.error.NotFoundException;
import com.khalid.user.domain.AuthProvider;
import com.khalid.user.domain.Role;
import com.khalid.user.domain.User;
import com.khalid.user.domain.UserIdentity;
import com.khalid.user.repository.UserIdentityRepository;
import com.khalid.user.repository.UserRepository;
import java.time.Clock;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

    private final UserRepository users;
    private final UserIdentityRepository identities;
    private final Clock clock;

    public UserService(UserRepository users, UserIdentityRepository identities, Clock clock) {
        this.users = users;
        this.identities = identities;
        this.clock = clock;
    }

    @Transactional
    public User findOrCreate(AuthProvider provider, String providerUserId, String email,
            String fullName, String avatarUrl, Set<Role> initialRoles) {
        Optional<UserIdentity> identity = identities.findByProviderAndProviderUserId(provider, providerUserId);
        if (identity.isPresent()) {
            User user = users.findById(identity.get().getUserId()).orElseThrow();
            user.updateProfile(fullName, avatarUrl);
            return user;
        }

        String normalizedEmail = email.strip().toLowerCase(Locale.ROOT);
        if (users.existsByEmail(normalizedEmail)) {
            throw new EmailAlreadyRegisteredException();
        }
        var now = clock.instant();
        User user = users.save(User.create(UUID.randomUUID(), normalizedEmail, fullName, avatarUrl, initialRoles, now));
        identities.save(UserIdentity.create(UUID.randomUUID(), user.getId(), provider, providerUserId, now));
        return user;
    }

    @Transactional(readOnly = true)
    public User getById(UUID id) {
        return users.findById(id).orElseThrow(() -> new NotFoundException("Usuário não encontrado."));
    }

    /** Roles atuais do banco; vazio se o usuário não existe mais. */
    @Transactional(readOnly = true)
    public Optional<Set<Role>> findRoles(UUID userId) {
        return users.findById(userId).map(User::getRoles);
    }
}
