package br.com.medclinic.infrastructure;

import static org.assertj.core.api.Assertions.*;

import br.com.medclinic.application.Actor;
import br.com.medclinic.application.ProfessionalDirectoryService;
import br.com.medclinic.application.ProfessionalRegistrationService;
import br.com.medclinic.application.ProfessionalStore;
import br.com.medclinic.domain.Professional;
import br.com.medclinic.domain.RuleViolation;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest(properties = "clinic.manager-password=test-manager-password")
@ActiveProfiles("test")
@Import(ProfessionalDirectoryTest.MailConfig.class)
class ProfessionalDirectoryTest {
    private static final Actor MANAGER = new Actor("gerente", "GERENTE");
    @Autowired ProfessionalRegistrationService registration;
    @Autowired ProfessionalDirectoryService directory;
    @Autowired ProfessionalStore store;

    @Test
    void searchesAndEditsWithVersionAndAudit() {
        Professional p = create("MEDICO");
        assertThat(directory.search(MANAGER, "  MÁRIA  ", "MEDICO", "ATIVO", 0, 10).items())
                .extracting(item -> item.id).contains(p.id);
        Professional changed = p.copy();
        changed.name = "Maria Alterada";
        changed.role = "SECRETARIO";
        directory.edit(MANAGER, p.id, p.version, changed);
        Professional saved = store.find(p.id).orElseThrow();
        assertThat(saved.crm).isEmpty();
        assertThat(saved.accessRevision).isGreaterThan(p.accessRevision);
        assertThat(store.events(p.id)).extracting(ProfessionalStore.Event::operation).contains("EDITAR");
        assertThatThrownBy(() -> directory.edit(MANAGER, p.id, p.version, changed))
                .isInstanceOf(RuleViolation.class);
    }

    @Test
    void emailChangeRevokesPasswordAndIssuesInvite() {
        Professional p = create("SECRETARIO");
        Professional changed = p.copy();
        changed.email = "novo-" + UUID.randomUUID() + "@exemplo.test";
        directory.edit(MANAGER, p.id, p.version, changed);
        Professional saved = store.find(p.id).orElseThrow();
        assertThat(saved.passwordHash).isNull();
        assertThat(store.latestInvite(p.id)).get().extracting(ProfessionalStore.Invite::recipientEmail)
                .isEqualTo(saved.email);
        assertThatThrownBy(() -> directory.edit(new Actor("medico", "MEDICO"), p.id, saved.version, changed))
                .isInstanceOf(RuntimeException.class);
    }

    private Professional create(String role) {
        Professional p = new Professional();
        p.name = "Mária Exemplo";
        p.cpf = "MEDICO".equals(role) ? "00000000191" : "00000001082";
        p.email = "p-" + UUID.randomUUID() + "@exemplo.test";
        p.role = role;
        if ("MEDICO".equals(role)) {
            p.crm = Long.toString(Math.abs(UUID.randomUUID().getMostSignificantBits() % 10000000));
            p.crmUf = "MT";
            p.specialty = "Clínica geral";
        }
        return registration.create(MANAGER, p);
    }

    @TestConfiguration
    static class MailConfig {
        @Bean @Primary br.com.medclinic.application.InvitationMail fakeMail() {
            return (recipient, link) -> {};
        }
    }
}
