package pe.edu.utp.crisol.acceso.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pe.edu.utp.crisol.acceso.security.UserPrincipal;
import pe.edu.utp.crisol.acceso.service.SessionIdentityMapper;
import pe.edu.utp.crisol.acceso.web.dto.CsrfResponse;
import pe.edu.utp.crisol.acceso.web.dto.LoginRequest;
import pe.edu.utp.crisol.acceso.web.dto.SessionIdentity;

import java.util.Locale;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final SessionAuthenticationStrategy sessionAuthenticationStrategy;
    private final SecurityContextRepository securityContextRepository;
    private final SessionIdentityMapper identityMapper;

    public AuthController(AuthenticationManager authenticationManager,
                          SessionAuthenticationStrategy loginSessionAuthenticationStrategy,
                          SecurityContextRepository securityContextRepository,
                          SessionIdentityMapper identityMapper) {
        this.authenticationManager = authenticationManager;
        this.sessionAuthenticationStrategy = loginSessionAuthenticationStrategy;
        this.securityContextRepository = securityContextRepository;
        this.identityMapper = identityMapper;
    }

    @GetMapping("/csrf")
    public CsrfResponse csrf(@RequestAttribute("_csrf") CsrfToken csrfToken) {
        return new CsrfResponse(csrfToken.getHeaderName(), csrfToken.getParameterName(), csrfToken.getToken());
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@Valid @RequestBody LoginRequest request,
                                  HttpServletRequest servletRequest,
                                  HttpServletResponse servletResponse) {
        try {
            Authentication authentication = authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(
                            request.correo().trim().toLowerCase(Locale.ROOT), request.contrasena()));

            sessionAuthenticationStrategy.onAuthentication(authentication, servletRequest, servletResponse);
            SecurityContext context = SecurityContextHolder.createEmptyContext();
            context.setAuthentication(authentication);
            SecurityContextHolder.setContext(context);
            securityContextRepository.saveContext(context, servletRequest, servletResponse);

            if (!(authentication.getPrincipal() instanceof UserPrincipal principal)) {
                SecurityContextHolder.clearContext();
                throw new AuthenticationServiceException("El proveedor devolvió un principal no compatible.");
            }
            SessionIdentity identity = identityMapper.from(principal);
            return ResponseEntity.ok(identity);
        } catch (AuthenticationException exception) {
            SecurityContextHolder.clearContext();
            ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                    HttpStatus.UNAUTHORIZED,
                    "No se pudo iniciar sesión. Revisa tus credenciales o contacta al administrador.");
            problem.setTitle("No se pudo iniciar sesión");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                    .body(problem);
        }
    }

    @GetMapping("/me")
    public SessionIdentity me(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof UserDetails details)
                || !(details instanceof UserPrincipal principal)) {
            throw new AuthenticationServiceException("La sesión no contiene una identidad autenticada.");
        }
        return identityMapper.from(principal);
    }
}
