package br.com.medclinic.application;

import br.com.medclinic.domain.Professional;
import br.com.medclinic.domain.ProfessionalRules;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class ProfessionalRegistrationService {
    private final ProfessionalStore store;
    private final ProfessionalInvitationService invitations;

    public ProfessionalRegistrationService(ProfessionalStore store, ProfessionalInvitationService invitations) {
        this.store = store;
        this.invitations = invitations;
    }

    public Professional create(Actor actor, Professional input) {
        if (!actor.isManager()) throw new AccessDenied();
        Professional p = input.copy();
        p.status = "ATIVO";
        p.passwordHash = null;
        ProfessionalRules.validate(p);
        ProfessionalRules.canonicalize(p);
        Instant now = Instant.now();
        p.createdAt = now;
        p.updatedAt = now;
        p.accessRevision = 1;
        ProfessionalInvitationService.Pending pending = store.transaction(() -> {
            store.save(p, -1);
            store.event(new ProfessionalStore.Event(
                    UUID.randomUUID(),
                    p.id,
                    now,
                    actor.username(),
                    actor.role(),
                    "CRIAR",
                    "name,cpf,email,role",
                    "SUCESSO"));
            return invitations.prepare(p, actor, now);
        });
        invitations.send(pending);
        return p;
    }
}
