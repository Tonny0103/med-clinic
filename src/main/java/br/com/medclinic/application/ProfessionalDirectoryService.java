package br.com.medclinic.application;

import br.com.medclinic.domain.Professional;
import br.com.medclinic.domain.ProfessionalRules;
import br.com.medclinic.domain.RuleViolation;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class ProfessionalDirectoryService {
    private final ProfessionalStore store;
    private final ProfessionalInvitationService invitations;

    public ProfessionalDirectoryService(ProfessionalStore store, ProfessionalInvitationService invitations) {
        this.store = store;
        this.invitations = invitations;
    }

    public Page<Professional> search(Actor actor, String name, String role, String status, int page, int size) {
        requireManager(actor);
        if (role == null) role = "";
        if (status == null) status = "";
        if (!Set.of("", "MEDICO", "SECRETARIO").contains(role)) throw new RuleViolation("role", "Perfil inválido.");
        if (!Set.of("", "ATIVO", "INATIVO").contains(status)) throw new RuleViolation("status", "Situação inválida.");
        return store.search(name, role, status, page, size);
    }

    public Professional edit(Actor actor, UUID id, long expectedVersion, Professional input) {
        requireManager(actor);
        Professional proposed = input.copy();
        ProfessionalRules.validate(proposed);
        ProfessionalRules.canonicalize(proposed);
        Update update = store.transaction(() -> {
            Professional current = store.find(id).orElseThrow();
            if (current.version != expectedVersion)
                throw new RuleViolation("version", "O cadastro foi alterado. Reabra e revise.");
            boolean emailChanged = !current.email.equals(proposed.email);
            boolean roleChanged = !current.role.equals(proposed.role);
            Professional p = current.copy();
            p.name = proposed.name;
            p.cpf = proposed.cpf;
            p.email = proposed.email;
            p.phone = proposed.phone;
            p.role = proposed.role;
            p.crm = proposed.crm;
            p.crmUf = proposed.crmUf;
            p.specialty = proposed.specialty;
            p.updatedAt = Instant.now();
            if (emailChanged || roleChanged) p.accessRevision++;
            if (emailChanged) p.passwordHash = null;
            store.save(p, expectedVersion);
            store.event(new ProfessionalStore.Event(
                    UUID.randomUUID(),
                    id,
                    p.updatedAt,
                    actor.username(),
                    actor.role(),
                    "EDITAR",
                    "name,cpf,email,phone,role,crm,crmUf,specialty",
                    "SUCESSO"));
            ProfessionalInvitationService.Pending pending =
                    emailChanged && "ATIVO".equals(p.status) ? invitations.prepare(p, actor, p.updatedAt) : null;
            return new Update(p, pending);
        });
        if (update.pending() != null) invitations.send(update.pending());
        return update.professional();
    }

    private void requireManager(Actor actor) {
        if (actor == null || !actor.isManager()) throw new AccessDenied();
    }

    private record Update(Professional professional, ProfessionalInvitationService.Pending pending) {}
}
