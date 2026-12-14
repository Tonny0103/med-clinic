package br.com.medclinic.domain;

import java.util.Locale;
import java.util.Set;

public final class ProfessionalRules {
    private static final Set<String> UFS = Set.of(
            "AC", "AL", "AP", "AM", "BA", "CE", "DF", "ES", "GO", "MA", "MT", "MS", "MG", "PA", "PB", "PR", "PE", "PI",
            "RJ", "RN", "RS", "RO", "RR", "SC", "SP", "SE", "TO");

    private ProfessionalRules() {}

    public static String normalizedEmail(String value) {
        return value == null ? "" : value.strip().toLowerCase(Locale.ROOT);
    }

    public static String normalizedCrm(String value) {
        return value == null ? "" : value.replaceAll("[^0-9]", "");
    }

    public static void validate(Professional p) {
        Rules.text("name", p.name, 160);
        Rules.require("cpf", Rules.validCpf(p.cpf), "Informe CPF válido.");
        String email = normalizedEmail(p.email);
        Rules.require(
                "email",
                email.length() <= 254 && email.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+"),
                "Informe e-mail válido.");
        Rules.require("role", Set.of("MEDICO", "SECRETARIO").contains(p.role), "Escolha Médico ou Secretário.");
        Rules.require("status", Set.of("ATIVO", "INATIVO").contains(p.status), "Situação inválida.");
        if (p.phone != null && !p.phone.isBlank()) Rules.phone("phone", p.phone);
        if ("MEDICO".equals(p.role)) {
            Rules.require("crm", normalizedCrm(p.crm).matches("[0-9]{1,12}"), "Informe número de CRM válido.");
            Rules.require(
                    "crmUf",
                    p.crmUf != null && UFS.contains(p.crmUf.strip().toUpperCase(Locale.ROOT)),
                    "Informe UF do CRM válida.");
            Rules.text("specialty", p.specialty, 120);
        }
    }

    public static void canonicalize(Professional p) {
        p.name = p.name == null ? "" : p.name.strip().replaceAll("\\s+", " ");
        p.cpf = Rules.digits(p.cpf);
        p.email = normalizedEmail(p.email);
        p.phone = p.phone == null ? "" : p.phone.strip();
        if ("MEDICO".equals(p.role)) {
            p.crm = normalizedCrm(p.crm);
            p.crmUf = p.crmUf == null ? "" : p.crmUf.strip().toUpperCase(Locale.ROOT);
            p.specialty = p.specialty == null ? "" : p.specialty.strip();
        } else {
            p.crm = "";
            p.crmUf = "";
            p.specialty = "";
        }
    }
}
