package br.com.medclinic.infrastructure;

import br.com.medclinic.application.ClinicStore;
import java.time.Instant;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.SecurityContextHolderFilter;

@Configuration
public class SecurityConfiguration {
    @Bean
    BCryptPasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    UserDetailsService users(
            @Value("${clinic.manager-password}") String manager,
            BCryptPasswordEncoder encoder,
            br.com.medclinic.application.ProfessionalStore professionals) {
        var managerUser = User.withUsername("gerente")
                .password(encoder.encode(secret(manager, "MANAGER_PASSWORD")))
                .roles("GERENTE")
                .build();
        return username -> {
            if ("gerente".equals(username)) return managerUser;
            return professionals
                    .findByEmail(username)
                    .filter(p -> "ATIVO".equals(p.status) && p.passwordHash != null)
                    .map(ProfessionalSessionGuard.Principal::new)
                    .orElseThrow(() -> new UsernameNotFoundException("Usuário ou senha inválidos."));
        };
    }

    private String secret(String value, String variable) {
        if (value == null || value.length() < 12)
            throw new IllegalStateException("Configure " + variable + " com ao menos 12 caracteres.");
        return value;
    }

    @Bean
    SecurityFilterChain security(
            HttpSecurity http, ClinicStore store, br.com.medclinic.application.ProfessionalStore professionals)
            throws Exception {
        http.authorizeHttpRequests(auth -> auth.requestMatchers("/login", "/style.css", "/error")
                        .permitAll()
                        .requestMatchers("/convites/**")
                        .permitAll()
                        .requestMatchers("/profissionais", "/profissionais/**")
                        .hasRole("GERENTE")
                        .requestMatchers("/mesclagem", "/mesclagem/**", "/auditoria")
                        .hasRole("GERENTE")
                        .requestMatchers(org.springframework.http.HttpMethod.POST, "/pacientes/**")
                        .hasAnyRole("RECEPCAO", "GERENTE")
                        .requestMatchers("/pacientes/*/editar")
                        .hasAnyRole("RECEPCAO", "GERENTE")
                        .anyRequest()
                        .hasAnyRole("RECEPCAO", "GERENTE", "MEDICO"))
                .formLogin(form -> form.loginPage("/login")
                        .defaultSuccessUrl("/pacientes", true)
                        .permitAll())
                .logout(logout -> logout.logoutSuccessUrl("/login?logout"))
                .csrf(Customizer.withDefaults())
                .headers(
                        headers -> headers.contentSecurityPolicy(
                                csp -> csp.policyDirectives(
                                        "default-src 'self'; script-src 'none'; object-src 'none'; frame-ancestors 'none'; form-action 'self'; base-uri 'self'")))
                .exceptionHandling(errors -> errors.accessDeniedHandler((request, response, exception) -> {
                    var auth = org.springframework.security.core.context.SecurityContextHolder.getContext()
                            .getAuthentication();
                    store.audit(new ClinicStore.Event(
                            UUID.randomUUID(),
                            Instant.now(),
                            auth == null
                                    ? "ANONIMO"
                                    : (auth.getPrincipal() instanceof ProfessionalSessionGuard.Principal p
                                            ? p.id().toString()
                                            : auth.getName()),
                            auth == null
                                    ? "ANONIMO"
                                    : auth.getAuthorities().stream()
                                            .map(a -> a.getAuthority().replaceFirst("^ROLE_", ""))
                                            .findFirst()
                                            .orElse("SEM_PERFIL"),
                            "ACESSO_NEGADO",
                            null,
                            "NEGADO",
                            "",
                            "",
                            ""));
                    response.sendError(403);
                }))
                .addFilterAfter(new ProfessionalSessionGuard(professionals), SecurityContextHolderFilter.class);
        return http.build();
    }
}
