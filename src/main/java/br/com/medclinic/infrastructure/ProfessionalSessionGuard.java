package br.com.medclinic.infrastructure;

import br.com.medclinic.application.ProfessionalStore;
import br.com.medclinic.domain.Professional;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Collection;
import java.util.UUID;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.filter.OncePerRequestFilter;

public class ProfessionalSessionGuard extends OncePerRequestFilter {
    private final ProfessionalStore store;

    public ProfessionalSessionGuard(ProfessionalStore store) {
        this.store = store;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof Principal principal) {
            Professional current = store.find(principal.id()).orElse(null);
            if (current == null
                    || !"ATIVO".equals(current.status)
                    || !current.email.equals(principal.getUsername())
                    || current.accessRevision != principal.revision()
                    || !current.role.equals(principal.role())) {
                var session = request.getSession(false);
                if (session != null) session.invalidate();
                SecurityContextHolder.clearContext();
                response.sendError(HttpServletResponse.SC_UNAUTHORIZED);
                return;
            }
        }
        chain.doFilter(request, response);
    }

    public static final class Principal implements UserDetails {
        private static final long serialVersionUID = 1L;
        private final UUID id;
        private final String email;
        private final String passwordHash;
        private final String role;
        private final long revision;

        public Principal(Professional p) {
            id = p.id;
            email = p.email;
            passwordHash = p.passwordHash;
            role = p.role;
            revision = p.accessRevision;
        }

        public UUID id() {
            return id;
        }

        public long revision() {
            return revision;
        }

        public String role() {
            return role;
        }

        @Override
        public Collection<? extends GrantedAuthority> getAuthorities() {
            return java.util.List.of(
                    new SimpleGrantedAuthority("ROLE_" + ("SECRETARIO".equals(role) ? "RECEPCAO" : role)));
        }

        @Override
        public String getPassword() {
            return passwordHash;
        }

        @Override
        public String getUsername() {
            return email;
        }

        @Override
        public boolean isEnabled() {
            return true;
        }
    }
}
