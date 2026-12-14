package br.com.medclinic.application;

import br.com.medclinic.domain.Professional;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

public interface ProfessionalStore {
    <T> T transaction(Supplier<T> work);

    Optional<Professional> find(UUID id);

    Optional<Professional> findByEmail(String email);

    Page<Professional> search(String name, String role, String status, int page, int size);

    void save(Professional professional, long expectedVersion);

    void invalidateInvites(UUID professionalId, Instant at);

    void createInvite(Invite invite);

    Optional<Invite> inviteByHash(String hash);

    Optional<Invite> latestInvite(UUID professionalId);

    void delivery(UUID inviteId, String status);

    boolean consumeInvite(UUID inviteId, Instant at);

    void event(Event event);

    List<Event> events(UUID professionalId);

    record Invite(
            UUID id,
            UUID professionalId,
            String tokenHash,
            String recipientEmail,
            Instant createdAt,
            Instant expiresAt,
            Instant consumedAt,
            Instant invalidatedAt,
            String deliveryStatus) {}

    record Event(
            UUID id,
            UUID professionalId,
            Instant at,
            String actorId,
            String actorRole,
            String operation,
            String changedFields,
            String outcome) {}
}
