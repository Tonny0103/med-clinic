package br.com.medclinic.infrastructure;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import br.com.medclinic.application.Actor;
import br.com.medclinic.application.ProfessionalInvitationService;
import br.com.medclinic.application.ProfessionalRegistrationService;
import br.com.medclinic.application.ProfessionalStatusService;
import br.com.medclinic.application.ProfessionalStore;
import br.com.medclinic.domain.Professional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = "clinic.manager-password=test-manager-password")
@ActiveProfiles("test")
@Import(ProfessionalStatusTest.MailConfig.class)
@org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc(
        print = org.springframework.boot.webmvc.test.autoconfigure.MockMvcPrint.NONE)
class ProfessionalStatusTest {
    private static final Actor MANAGER = new Actor("gerente", "GERENTE");

    @Autowired
    ProfessionalRegistrationService registration;

    @Autowired
    ProfessionalStatusService status;

    @Autowired
    ProfessionalInvitationService invitations;

    @Autowired
    ProfessionalStore store;

    @Autowired
    MailCapture mail;

    @Autowired
    MockMvc web;

    @Test
    void inactiveProfessionalRetainsHistoryAndCannotAcceptInvite() {
        Professional p = create();
        String token = mail.token();
        status.change(MANAGER, p.id, p.version, "INATIVO");
        Professional inactive = store.find(p.id).orElseThrow();
        assertThat(inactive.status).isEqualTo("INATIVO");
        assertThat(inactive.id).isEqualTo(p.id);
        assertThat(inactive.accessRevision).isGreaterThan(p.accessRevision);
        assertThat(invitations.valid(token)).isFalse();
        assertThat(store.events(p.id))
                .extracting(ProfessionalStore.Event::operation)
                .contains("CRIAR", "INATIVAR");
        assertThatThrownBy(() -> status.change(new Actor("medico", "MEDICO"), p.id, inactive.version, "ATIVO"))
                .isInstanceOf(RuntimeException.class);
    }

    @Test
    void reactivationWithoutPasswordIssuesNewInvite() {
        Professional p = create();
        status.change(MANAGER, p.id, p.version, "INATIVO");
        Professional inactive = store.find(p.id).orElseThrow();
        status.change(MANAGER, p.id, inactive.version, "ATIVO");
        assertThat(store.find(p.id).orElseThrow().status).isEqualTo("ATIVO");
        assertThat(store.latestInvite(p.id))
                .get()
                .extracting(ProfessionalStore.Invite::deliveryStatus)
                .isEqualTo("ENVIADO");
    }

    @Test
    void existingSessionStopsAfterInactivationAndOldPasswordCannotLogin() throws Exception {
        Professional p = create();
        invitations.accept(mail.token(), "SenhaFicticia123!");
        Professional active = store.find(p.id).orElseThrow();
        MockHttpSession session =
                (MockHttpSession)
                        web.perform(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders
                                        .formLogin("/login")
                                        .user(active.email)
                                        .password("SenhaFicticia123!"))
                                .andExpect(org.springframework.security.test.web.servlet.response
                                        .SecurityMockMvcResultMatchers.authenticated())
                                .andReturn()
                                .getRequest()
                                .getSession(false);
        status.change(MANAGER, p.id, active.version, "INATIVO");
        web.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/")
                        .session(session))
                .andExpect(status().isUnauthorized());
        web.perform(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin(
                                "/login")
                        .user(active.email)
                        .password("SenhaFicticia123!"))
                .andExpect(
                        org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers
                                .unauthenticated());
        web.perform(
                        org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete(
                                        "/profissionais/" + p.id)
                                .with(org.springframework.security.test.web.servlet.request
                                        .SecurityMockMvcRequestPostProcessors.user("gerente")
                                        .roles("GERENTE"))
                                .with(org.springframework.security.test.web.servlet.request
                                        .SecurityMockMvcRequestPostProcessors.csrf()))
                .andExpect(status().isMethodNotAllowed());
    }

    private Professional create() {
        Professional p = new Professional();
        p.name = "Profissional fictício";
        p.cpf = cpf();
        p.email = "status-" + UUID.randomUUID() + "@exemplo.test";
        p.role = "SECRETARIO";
        return registration.create(MANAGER, p);
    }

    private String cpf() {
        String value = String.format("%09d", Math.abs(UUID.randomUUID().getMostSignificantBits() % 1000000000L));
        for (int size = 9; size <= 10; size++) {
            int sum = 0;
            for (int i = 0; i < size; i++) sum += (value.charAt(i) - '0') * (size + 1 - i);
            int digit = (sum * 10) % 11;
            value += digit == 10 ? "0" : Integer.toString(digit);
        }
        return value;
    }

    @TestConfiguration
    static class MailConfig {
        @Bean
        @Primary
        MailCapture mailCapture() {
            return new MailCapture();
        }
    }

    static class MailCapture implements br.com.medclinic.application.InvitationMail {
        final AtomicReference<String> link = new AtomicReference<>();

        @Override
        public void send(String recipient, String value) {
            link.set(value);
        }

        String token() {
            return link.get().substring(link.get().lastIndexOf('/') + 1);
        }
    }
}
