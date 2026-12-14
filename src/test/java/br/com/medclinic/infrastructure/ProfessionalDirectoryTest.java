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

    @Autowired
    ProfessionalRegistrationService registration;

    @Autowired
    ProfessionalDirectoryService directory;

    @Autowired
    ProfessionalStore store;

    @Test
    void searchesAndEditsWithVersionAndAudit() {
        Professional p = create("MEDICO");
        assertThat(directory
                        .search(MANAGER, "  MÁRIA  ", "MEDICO", "ATIVO", 0, 10)
                        .items())
                .extracting(item -> item.id)
                .contains(p.id);
        Professional changed = p.copy();
        changed.name = "Maria Alterada";
        changed.role = "SECRETARIO";
        directory.edit(MANAGER, p.id, p.version, changed);
        Professional saved = store.find(p.id).orElseThrow();
        assertThat(saved.crm).isEmpty();
        assertThat(saved.accessRevision).isGreaterThan(p.accessRevision);
        assertThat(store.events(p.id))
                .extracting(ProfessionalStore.Event::operation)
                .contains("EDITAR");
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
        assertThat(store.latestInvite(p.id))
                .get()
                .extracting(ProfessionalStore.Invite::recipientEmail)
                .isEqualTo(saved.email);
        assertThatThrownBy(() -> directory.edit(new Actor("medico", "MEDICO"), p.id, saved.version, changed))
                .isInstanceOf(RuntimeException.class);
    }

    @Test
    void editingCannotReuseCpfEmailOrCrmUf() {
        Professional first = create("MEDICO");
        Professional second = create("MEDICO");
        Professional changed = second.copy();
        changed.cpf = first.cpf;
        assertThatThrownBy(() -> directory.edit(MANAGER, second.id, second.version, changed))
                .isInstanceOf(RuleViolation.class)
                .hasMessageContaining("CPF já cadastrado");
        changed.cpf = second.cpf;
        changed.email = first.email;
        assertThatThrownBy(() -> directory.edit(MANAGER, second.id, second.version, changed))
                .isInstanceOf(RuleViolation.class)
                .hasMessageContaining("E-mail já cadastrado");
        changed.email = second.email;
        changed.crm = first.crm;
        changed.crmUf = first.crmUf;
        assertThatThrownBy(() -> directory.edit(MANAGER, second.id, second.version, changed))
                .isInstanceOf(RuleViolation.class)
                .hasMessageContaining("CRM/UF já cadastrado");
        assertThat(store.find(second.id).orElseThrow().version).isEqualTo(second.version);
    }

    private Professional create(String role) {
        Professional p = new Professional();
        p.name = "Mária Exemplo";
        p.cpf = cpf();
        p.email = "p-" + UUID.randomUUID() + "@exemplo.test";
        p.role = role;
        if ("MEDICO".equals(role)) {
            p.crm = Long.toString(Math.abs(UUID.randomUUID().getMostSignificantBits() % 10000000));
            p.crmUf = "MT";
            p.specialty = "Clínica geral";
        }
        return registration.create(MANAGER, p);
    }

    private String cpf() {
        String base = String.format("%09d", Math.abs(UUID.randomUUID().getMostSignificantBits() % 1000000000L));
        String value = base;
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
        br.com.medclinic.application.InvitationMail fakeMail() {
            return (recipient, link) -> {};
        }
    }
}
