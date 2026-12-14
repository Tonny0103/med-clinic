package br.com.medclinic.infrastructure;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import br.com.medclinic.application.Actor;
import br.com.medclinic.application.InvitationMail;
import br.com.medclinic.application.ProfessionalInvitationService;
import br.com.medclinic.application.ProfessionalRegistrationService;
import br.com.medclinic.application.ProfessionalStore;
import br.com.medclinic.domain.Professional;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@ActiveProfiles("test")
@Import(ProfessionalAccessTest.FakeMailConfiguration.class)
@org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc(
        print = org.springframework.boot.webmvc.test.autoconfigure.MockMvcPrint.NONE)
class ProfessionalAccessTest {
    private static final String MANAGER_SECRET = UUID.randomUUID().toString();

    @DynamicPropertySource
    static void secrets(DynamicPropertyRegistry properties) {
        properties.add("clinic.manager-password", () -> MANAGER_SECRET);
        properties.add("clinic.reception-password", () -> UUID.randomUUID().toString());
        properties.add("clinic.doctor-password", () -> UUID.randomUUID().toString());
    }

    @Autowired
    ProfessionalRegistrationService registration;

    @Autowired
    ProfessionalInvitationService invitations;

    @Autowired
    ProfessionalStore store;

    @Autowired
    FakeMail mail;

    @Autowired
    MockMvc web;

    @Autowired
    org.springframework.jdbc.core.JdbcTemplate jdbc;

    @Test
    void registrationInvitationAndLoginUseIndividualIdentity() throws Exception {
        Professional doctor = professional("MEDICO");
        Professional created = registration.create(new Actor("gerente", "GERENTE"), doctor);
        assertThat(store.find(created.id)).isPresent();
        assertThat(store.events(created.id))
                .extracting(ProfessionalStore.Event::operation)
                .contains("CRIAR");
        web.perform(
                        org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/profissionais")
                                .with(org.springframework.security.test.web.servlet.request
                                        .SecurityMockMvcRequestPostProcessors.user("gerente")
                                        .roles("GERENTE")))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Profissionais")));
        web.perform(
                        org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(
                                        "/profissionais/" + created.id)
                                .with(org.springframework.security.test.web.servlet.request
                                        .SecurityMockMvcRequestPostProcessors.user("gerente")
                                        .roles("GERENTE")))
                .andExpect(status().isOk());
        String token = mail.lastLink.get().substring(mail.lastLink.get().lastIndexOf('/') + 1);
        assertThat(token).isNotBlank();
        assertThat(store.inviteByHash(token)).isEmpty();
        invitations.accept(token, "SenhaFicticia123!");
        assertThatThrownBy(() -> invitations.accept(token, "OutraSenha123!")).isInstanceOf(RuntimeException.class);
        web.perform(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin(
                                "/login")
                        .user(created.email)
                        .password("SenhaFicticia123!"))
                .andExpect(
                        org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers
                                .authenticated()
                                .withRoles("MEDICO"));
        web.perform(
                        org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/profissionais")
                                .with(org.springframework.security.test.web.servlet.request
                                        .SecurityMockMvcRequestPostProcessors.user(created.email)
                                        .roles("MEDICO")))
                .andExpect(status().isForbidden());
    }

    @Test
    void professionalCannotLoginBeforeAcceptingInviteAndManagerCanOpenRegistration() throws Exception {
        Professional secretary = professional("SECRETARIO");
        Professional created = registration.create(new Actor("gerente", "GERENTE"), secretary);
        web.perform(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin(
                                "/login")
                        .user(created.email)
                        .password("NaoDefinida123!"))
                .andExpect(
                        org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers
                                .unauthenticated());
        web.perform(
                        org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/profissionais/novo")
                                .with(org.springframework.security.test.web.servlet.request
                                        .SecurityMockMvcRequestPostProcessors.user("gerente")
                                        .roles("GERENTE")))
                .andExpect(status().isOk());
        web.perform(
                        org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/profissionais")
                                .with(org.springframework.security.test.web.servlet.request
                                        .SecurityMockMvcRequestPostProcessors.user("secretaria")
                                        .roles("RECEPCAO")))
                .andExpect(status().isForbidden());
    }

    @Test
    void failedDeliveryStaysVisibleAndExpiredLinkCannotSetPassword() {
        Professional p = professional("SECRETARIO");
        p.cpf = "00000001163";
        mail.fail = true;
        try {
            Professional created = registration.create(new Actor("gerente", "GERENTE"), p);
            assertThat(store.latestInvite(created.id))
                    .get()
                    .extracting(ProfessionalStore.Invite::deliveryStatus)
                    .isEqualTo("FALHOU");
            String token = mail.lastLink.get().substring(mail.lastLink.get().lastIndexOf('/') + 1);
            jdbc.update(
                    "update professional_invites set expires_at=? where professional_id=?",
                    Timestamp.from(Instant.now().minusSeconds(60)),
                    created.id.toString());
            assertThatThrownBy(() -> invitations.accept(token, "SenhaFicticia123!"))
                    .isInstanceOf(RuntimeException.class);
        } finally {
            mail.fail = false;
        }
    }

    @Test
    void invitePageAcceptsPasswordOnceWithoutExposingInvalidLink() throws Exception {
        Professional p = professional("SECRETARIO");
        p.cpf = "00000000272";
        registration.create(new Actor("gerente", "GERENTE"), p);
        String token = mail.lastLink.get().substring(mail.lastLink.get().lastIndexOf('/') + 1);
        web.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/convites/" + token))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")));
        web.perform(
                        org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/convites/" + token)
                                .param("password", "SenhaFicticia123!")
                                .param("confirmation", "SenhaFicticia123!")
                                .with(org.springframework.security.test.web.servlet.request
                                        .SecurityMockMvcRequestPostProcessors.csrf()))
                .andExpect(status().is3xxRedirection());
        web.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/convites/" + token))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("inválido ou expirado")));
    }

    private Professional professional(String role) {
        Professional p = new Professional();
        p.name = "Profissional fictício";
        p.cpf = role.equals("MEDICO") ? "00000000191" : "00000001082";
        p.email = "pessoa-" + UUID.randomUUID() + "@exemplo.test";
        p.role = role;
        if (role.equals("MEDICO")) {
            p.crm = Long.toString(Math.abs(UUID.randomUUID().getMostSignificantBits() % 100000000L));
            p.crmUf = "MT";
            p.specialty = "Clínica geral";
        }
        return p;
    }

    @TestConfiguration
    static class FakeMailConfiguration {
        @Bean
        @Primary
        FakeMail fakeMail() {
            return new FakeMail();
        }
    }

    static class FakeMail implements InvitationMail {
        final AtomicReference<String> lastLink = new AtomicReference<>();
        volatile boolean fail;

        @Override
        public void send(String recipient, String link) {
            lastLink.set(link);
            if (fail) throw new IllegalStateException("SMTP indisponível");
        }
    }
}
