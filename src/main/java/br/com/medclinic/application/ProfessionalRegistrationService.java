package br.com.medclinic.application;

import br.com.medclinic.domain.Professional;
import br.com.medclinic.domain.ProfessionalRules;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class ProfessionalRegistrationService {
    private final ProfessionalStore store;
    private final SecureRandom random = new SecureRandom();

    public ProfessionalRegistrationService(ProfessionalStore store) {
        this.store = store;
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
        byte[] token = new byte[32];
        random.nextBytes(token);
        String hash;
        try {
            hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token));
        } catch (java.security.NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
        return store.transaction(() -> {
            store.save(p, -1);
            store.createInvite(new ProfessionalStore.Invite(
                    UUID.randomUUID(), p.id, hash, p.email, now, now.plus(48, ChronoUnit.HOURS),
                    null, null, "PENDENTE"));
            store.event(new ProfessionalStore.Event(
                    UUID.randomUUID(), p.id, now, actor.username(), actor.role(), "CRIAR", "name,cpf,email,role", "SUCESSO"));
            return p;
        });
    }
}
