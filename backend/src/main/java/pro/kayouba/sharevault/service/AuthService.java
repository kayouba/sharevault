package pro.kayouba.sharevault.service;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pro.kayouba.sharevault.domain.AppUser;
import pro.kayouba.sharevault.domain.Role;
import pro.kayouba.sharevault.repository.AppUserRepository;
import pro.kayouba.sharevault.security.IssuedToken;
import pro.kayouba.sharevault.security.JwtService;

@Service
public class AuthService {

    private final AppUserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final Clock clock;
    private final String dummyHash;

    public AuthService(AppUserRepository users, PasswordEncoder passwordEncoder, JwtService jwtService, Clock clock) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.clock = clock;
        this.dummyHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    @Transactional
    public AppUser register(String email, String password, String displayName) {
        String normalizedEmail = AppUser.normalizeEmail(email);
        if (users.existsByEmail(normalizedEmail)) {
            throw new EmailAlreadyUsedException();
        }
        return users.save(new AppUser(normalizedEmail, passwordEncoder.encode(password), displayName.trim(),
                Role.USER, Instant.now(clock)));
    }

    /**
     * Même exception et même coût BCrypt que l'email existe ou non, pour ne pas révéler les comptes existants.
     */
    @Transactional(readOnly = true)
    public IssuedToken login(String email, String password) {
        Optional<AppUser> user = users.findByEmail(AppUser.normalizeEmail(email));
        String hashToCheck = user.map(AppUser::getPasswordHash).orElse(dummyHash);
        boolean passwordMatches = passwordEncoder.matches(password, hashToCheck);
        if (user.isEmpty() || !passwordMatches || !user.get().isEnabled()) {
            throw new BadCredentialsException("Identifiants invalides");
        }
        return jwtService.issue(user.get());
    }

    /**
     * Un token encore valide peut survivre à la désactivation du compte : il est alors refusé comme un échec
     * d'authentification.
     */
    @Transactional(readOnly = true)
    public AppUser currentUser(UUID userId) {
        return users.findById(userId)
                .filter(AppUser::isEnabled)
                .orElseThrow(() -> new BadCredentialsException("Compte introuvable ou désactivé"));
    }
}
