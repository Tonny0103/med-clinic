package br.com.medclinic.domain;

import static org.assertj.core.api.Assertions.*;

import org.junit.jupiter.api.Test;

class ProfessionalRulesTest {
    @Test
    void validatesRequiredAndOptionalFields() {
        Professional p = secretary();
        assertThatCode(() -> ProfessionalRules.validate(p)).doesNotThrowAnyException();
        p.cpf = "00000000190";
        assertThatThrownBy(() -> ProfessionalRules.validate(p))
                .isInstanceOf(RuleViolation.class)
                .hasMessageContaining("CPF");
        p.cpf = "00000000191";
        p.email = "sem-arroba";
        assertThatThrownBy(() -> ProfessionalRules.validate(p))
                .isInstanceOf(RuleViolation.class)
                .hasMessageContaining("e-mail");
    }

    @Test
    void doctorRequiresCrmUfAndSpecialtyAndNormalizesIdentifiers() {
        Professional p = secretary();
        p.role = "MEDICO";
        assertThatThrownBy(() -> ProfessionalRules.validate(p))
                .isInstanceOf(RuleViolation.class)
                .hasMessageContaining("CRM");
        p.crm = "  12345 ";
        p.crmUf = "mt";
        p.specialty = "Clínica geral";
        assertThatCode(() -> ProfessionalRules.validate(p)).doesNotThrowAnyException();
        assertThat(ProfessionalRules.normalizedEmail("  MEDICA@EXEMPLO.TEST  "))
                .isEqualTo("medica@exemplo.test");
        assertThat(ProfessionalRules.normalizedCrm(" 001-23 ")).isEqualTo("00123");
    }

    private Professional secretary() {
        Professional p = new Professional();
        p.name = "Pessoa fictícia";
        p.cpf = "00000000191";
        p.email = "pessoa@exemplo.test";
        p.role = "SECRETARIO";
        p.status = "ATIVO";
        return p;
    }
}
