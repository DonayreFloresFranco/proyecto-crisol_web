package pe.edu.utp.crisol.acceso.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.web.filter.OncePerRequestFilter;
import pe.edu.utp.crisol.acceso.domain.AccountStatus;
import pe.edu.utp.crisol.acceso.domain.UserAccount;
import pe.edu.utp.crisol.acceso.repository.UserAccountRepository;

import java.io.IOException;

/** Refreshes active users' authorities from PostgreSQL for every authenticated request. */
public final class CurrentAccountSessionFilter extends OncePerRequestFilter {

    private final UserAccountRepository users;
    private final SecurityContextRepository contexts;

    public CurrentAccountSessionFilter(UserAccountRepository users, SecurityContextRepository contexts) {
        this.users = users;
        this.contexts = contexts;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication existing = SecurityContextHolder.getContext().getAuthentication();
        if (users == null || existing == null || !(existing.getPrincipal() instanceof UserPrincipal principal)) {
            chain.doFilter(request, response);
            return;
        }

        UserAccount account = users.findWithRoleAndClientById(principal.idUsuario()).orElse(null);
        if (account == null || account.getStatus() != AccountStatus.ACTIVO) {
            SecurityContextHolder.clearContext();
            HttpSession session = request.getSession(false);
            if (session != null) session.invalidate();
            chain.doFilter(request, response);
            return;
        }

        UserPrincipal refreshedPrincipal = new UserPrincipal(
                account.getId(), account.getFullName(), account.getEmail(), account.getPasswordHash(),
                account.getRole().getName(), account.getStatus(),
                account.getClient() == null ? null : account.getClient().getId(),
                account.getClient() == null ? null : account.getClient().getBusinessName());
        UsernamePasswordAuthenticationToken refreshed = UsernamePasswordAuthenticationToken.authenticated(
                refreshedPrincipal, null, refreshedPrincipal.getAuthorities());
        refreshed.setDetails(existing.getDetails());
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(refreshed);
        SecurityContextHolder.setContext(context);
        contexts.saveContext(context, request, response);
        chain.doFilter(request, response);
    }
}
