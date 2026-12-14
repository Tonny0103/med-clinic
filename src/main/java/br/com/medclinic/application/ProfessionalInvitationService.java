package br.com.medclinic.application;

import br.com.medclinic.domain.Professional;
import br.com.medclinic.domain.RuleViolation;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class ProfessionalInvitationService {
    private final ProfessionalStore store;
    private final InvitationMail mail;
    private final PasswordEncoder passwords;
    private final String publicUrl;
    private final SecureRandom random = new SecureRandom();

    public ProfessionalInvitationService(
            ProfessionalStore store,
            InvitationMail mail,
            PasswordEncoder passwords,
            @Value("${clinic.public-url}") String publicUrl) {
        this.store = store;
        this.mail = mail;
        this.passwords = passwords;
        this.publicUrl = publicUrl.replaceAll("/+$", "");
    }

    public Pending prepare(Professional p, Actor actor, Instant now) {
        store.invalidateInvites(p.id, now);
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        UUID id = UUID.randomUUID();
        store.createInvite(new ProfessionalStore.Invite(
                id, p.id, hash(token), p.email, now, now.plus(48, ChronoUnit.HOURS), null, null, "PENDENTE"));
        store.event(new ProfessionalStore.Event(
                UUID.randomUUID(), p.id, now, actor.username(), actor.role(), "CONVITE", "email", "PENDENTE"));
        return new Pending(id, p.id, p.email, token);
    }

    public String issue(Actor actor, UUID professionalId) {
        if (!actor.isManager()) throw new AccessDenied();
        Pending pending = store.transaction(() -> {
            Professional p = store.find(professionalId).orElseThrow();
            if (!"ATIVO".equals(p.status)) throw new RuleViolation("status", "Profissional inativo.");
            return prepare(p, actor, Instant.now());
        });
        return send(pending);
    }

    public String send(Pending pending) {
        String state;
        try {
            mail.send(pending.recipient(), publicUrl + "/convites/" + pending.token());
            state = "ENVIADO";
        } catch (RuntimeException failure) {
            state = "FALHOU";
        }
        String finalState = state;
        store.transaction(() -> {
            store.delivery(pending.id(), finalState);
            store.event(new ProfessionalStore.Event(
                    UUID.randomUUID(),
                    pending.professionalId(),
                    Instant.now(),
                    "SISTEMA",
                    "SISTEMA",
                    "ENVIO_CONVITE",
                    "",
                    finalState));
            return null;
        });
        return state;
    }

    public boolean valid(String token) {
        if (token == null || !token.matches("[A-Za-z0-9_-]{43}")) return false;
        return store.inviteByHash(hash(token))
                .map(invite -> {
                    Professional p = store.find(invite.professionalId()).orElse(null);
                    return p != null
                            && "ATIVO".equals(p.status)
                            && p.email.equals(invite.recipientEmail())
                            && invite.consumedAt() == null
                            && invite.invalidatedAt() == null
                            && Instant.now().isBefore(invite.expiresAt());
                })
                .orElse(false);
    }

    public void accept(String token, String password) {
        if (!valid(token)) throw new RuleViolation("token", "Convite inválido ou expirado.");
        if (password == null || password.length() < 12 || password.length() > 72)
            throw new RuleViolation("password", "Use uma senha de 12 a 72 caracteres.");
        store.transaction(() -> {
            ProfessionalStore.Invite invite = store.inviteByHash(hash(token)).orElseThrow();
            Professional p = store.find(invite.professionalId()).orElseThrow();
            if (!"ATIVO".equals(p.status)
                    || !p.email.equals(invite.recipientEmail())
                    || invite.consumedAt() != null
                    || invite.invalidatedAt() != null
                    || !Instant.now().isBefore(invite.expiresAt()))
                throw new RuleViolation("token", "Convite inválido ou expirado.");
            Instant now = Instant.now();
            if (!store.consumeInvite(invite.id(), now))
                throw new RuleViolation("token", "Convite inválido ou expirado.");
            long version = p.version;
            p.passwordHash = passwords.encode(password);
            p.accessRevision++;
            p.updatedAt = now;
            store.save(p, version);
            store.event(new ProfessionalStore.Event(
                    UUID.randomUUID(), p.id, now, p.id.toString(), p.role, "ATIVAR_ACESSO", "password", "SUCESSO"));
            return null;
        });
    }

    private String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (java.security.NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    public record Pending(UUID id, UUID professionalId, String recipient, String token) {}
}
