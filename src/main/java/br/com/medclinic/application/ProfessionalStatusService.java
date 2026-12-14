package br.com.medclinic.application;

import br.com.medclinic.domain.Professional;
import br.com.medclinic.domain.RuleViolation;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class ProfessionalStatusService {
    private final ProfessionalStore store;
    private final ProfessionalInvitationService invitations;

    public ProfessionalStatusService(ProfessionalStore store, ProfessionalInvitationService invitations) {
        this.store = store;
        this.invitations = invitations;
    }

    public Professional change(Actor actor, UUID id, long expectedVersion, String target) {
        if (actor == null || !actor.isManager()) throw new AccessDenied();
        if (!Set.of("ATIVO", "INATIVO").contains(target)) throw new RuleViolation("status", "Situação inválida.");
        Transition transition = store.transaction(() -> {
            Professional p = store.find(id).orElseThrow();
            if (p.version != expectedVersion)
                throw new RuleViolation("version", "O cadastro foi alterado. Reabra e revise.");
            if (p.status.equals(target)) throw new RuleViolation("status", "O profissional já está nesta situação.");
            Instant now = Instant.now();
            p.status = target;
            p.accessRevision++;
            p.updatedAt = now;
            store.save(p, expectedVersion);
            store.invalidateInvites(id, now);
            store.event(new ProfessionalStore.Event(
                    UUID.randomUUID(),
                    id,
                    now,
                    actor.username(),
                    actor.role(),
                    "ATIVO".equals(target) ? "REATIVAR" : "INATIVAR",
                    "status",
                    "SUCESSO"));
            ProfessionalInvitationService.Pending pending =
                    "ATIVO".equals(target) && p.passwordHash == null ? invitations.prepare(p, actor, now) : null;
            return new Transition(p, pending);
        });
        if (transition.pending() != null) invitations.send(transition.pending());
        return transition.professional();
    }

    private record Transition(Professional professional, ProfessionalInvitationService.Pending pending) {}
}
