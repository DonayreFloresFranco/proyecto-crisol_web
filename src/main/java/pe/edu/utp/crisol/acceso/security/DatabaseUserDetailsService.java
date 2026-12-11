package pe.edu.utp.crisol.acceso.security;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import pe.edu.utp.crisol.acceso.domain.UserAccount;
import pe.edu.utp.crisol.acceso.repository.UserAccountRepository;
import pe.edu.utp.crisol.acceso.service.UserAccountService;

@Service
public class DatabaseUserDetailsService implements UserDetailsService {

    private final UserAccountRepository users;

    public DatabaseUserDetailsService(UserAccountRepository users) {
        this.users = users;
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        String normalizedEmail = UserAccountService.normalizeEmail(username);
        UserAccount user = users.findByEmail(normalizedEmail)
                .orElseThrow(() -> new UsernameNotFoundException("Credenciales no válidas."));

        return new UserPrincipal(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getPasswordHash(),
                user.getRole().getName(),
                user.getStatus(),
                user.getClient() == null ? null : user.getClient().getId(),
                user.getClient() == null ? null : user.getClient().getBusinessName());
    }
}
