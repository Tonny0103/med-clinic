package br.com.medclinic.infrastructure;

import br.com.medclinic.application.Page;
import br.com.medclinic.application.ProfessionalStore;
import br.com.medclinic.domain.Professional;
import br.com.medclinic.domain.ProfessionalRules;
import br.com.medclinic.domain.RuleViolation;
import br.com.medclinic.domain.Rules;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Repository
public class JdbcProfessionalStore implements ProfessionalStore {
    private final JdbcTemplate jdbc;
    private final TransactionTemplate transactions;

    public JdbcProfessionalStore(JdbcTemplate jdbc, PlatformTransactionManager manager) {
        this.jdbc = jdbc;
        this.transactions = new TransactionTemplate(manager);
    }

    @Override
    public <T> T transaction(Supplier<T> work) {
        return transactions.execute(status -> work.get());
    }

    @Override
    public Optional<Professional> find(UUID id) {
        return jdbc.query("select * from professionals where id=?", (r, n) -> professional(r), id.toString()).stream()
                .findFirst();
    }

    @Override
    public Optional<Professional> findByEmail(String email) {
        return jdbc
                .query(
                        "select * from professionals where email_normalized=?",
                        (r, n) -> professional(r),
                        ProfessionalRules.normalizedEmail(email))
                .stream()
                .findFirst();
    }

    @Override
    public Page<Professional> search(String name, String role, String status, int page, int size) {
        int safeSize = Math.max(1, Math.min(size, 100));
        int safePage = Math.max(0, page);
        String sql =
                " from professionals where name_normalized like ? and (? = '' or role = ?) and (? = '' or status = ?)";
        String term = "%"
                + Rules.normalize(name)
                        .replace("\\", "\\\\")
                        .replace("%", "\\%")
                        .replace("_", "\\_") + "%";
        String escapedSql = sql.replace("name_normalized like ?", "name_normalized like ? escape '\\'");
        Object[] filters = {term, role, role, status, status};
        int total = jdbc.queryForObject("select count(*)" + escapedSql, Integer.class, filters);
        List<Professional> items = jdbc.query(
                "select *" + escapedSql + " order by name_normalized,id limit ? offset ?",
                (r, n) -> professional(r),
                term,
                role,
                role,
                status,
                status,
                safeSize,
                safePage * safeSize);
        return new Page<>(items, safePage, total);
    }

    @Override
    public void save(Professional p, long expectedVersion) {
        ProfessionalRules.canonicalize(p);
        String crm = "MEDICO".equals(p.role) ? p.crm : null;
        String uf = "MEDICO".equals(p.role) ? p.crmUf : null;
        String specialty = "MEDICO".equals(p.role) ? p.specialty : null;
        try {
            if (expectedVersion < 0) {
                p.version = 1;
                jdbc.update(
                        "insert into professionals(id,name,name_normalized,cpf,email,email_normalized,phone,role,status,crm,crm_normalized,crm_uf,specialty,password_hash,version,access_revision,created_at,updated_at) values(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                        p.id.toString(),
                        p.name,
                        Rules.normalize(p.name),
                        p.cpf,
                        p.email,
                        p.email,
                        p.phone.isBlank() ? null : p.phone,
                        p.role,
                        p.status,
                        crm,
                        crm,
                        uf,
                        specialty,
                        p.passwordHash,
                        p.version,
                        p.accessRevision,
                        Timestamp.from(p.createdAt),
                        Timestamp.from(p.updatedAt));
            } else {
                p.version = expectedVersion + 1;
                int changed = jdbc.update(
                        "update professionals set name=?,name_normalized=?,cpf=?,email=?,email_normalized=?,phone=?,role=?,status=?,crm=?,crm_normalized=?,crm_uf=?,specialty=?,password_hash=?,version=?,access_revision=?,updated_at=? where id=? and version=?",
                        p.name,
                        Rules.normalize(p.name),
                        p.cpf,
                        p.email,
                        p.email,
                        p.phone.isBlank() ? null : p.phone,
                        p.role,
                        p.status,
                        crm,
                        crm,
                        uf,
                        specialty,
                        p.passwordHash,
                        p.version,
                        p.accessRevision,
                        Timestamp.from(p.updatedAt),
                        p.id.toString(),
                        expectedVersion);
                if (changed != 1) throw new RuleViolation("version", "O cadastro foi alterado. Reabra e revise.");
            }
        } catch (DataIntegrityViolationException conflict) {
            String message = conflict.getMostSpecificCause()
                    .getMessage()
                    .split("(?i); SQL statement|\\R", 2)[0]
                    .toLowerCase(java.util.Locale.ROOT);
            if (message.contains("email")) throw new RuleViolation("email", "E-mail já cadastrado");
            if (message.contains("crm")) throw new RuleViolation("crm", "CRM/UF já cadastrado");
            if (message.contains("cpf")) throw new RuleViolation("cpf", "CPF já cadastrado");
            throw conflict;
        }
    }

    @Override
    public void invalidateInvites(UUID professionalId, Instant at) {
        jdbc.update(
                "update professional_invites set invalidated_at=? where professional_id=? and consumed_at is null and invalidated_at is null",
                Timestamp.from(at),
                professionalId.toString());
    }

    @Override
    public void createInvite(Invite invite) {
        jdbc.update(
                "insert into professional_invites(id,professional_id,token_hash,recipient_email,created_at,expires_at,consumed_at,invalidated_at,delivery_status) values(?,?,?,?,?,?,?,?,?)",
                invite.id().toString(),
                invite.professionalId().toString(),
                invite.tokenHash(),
                invite.recipientEmail(),
                Timestamp.from(invite.createdAt()),
                Timestamp.from(invite.expiresAt()),
                timestamp(invite.consumedAt()),
                timestamp(invite.invalidatedAt()),
                invite.deliveryStatus());
    }

    @Override
    public Optional<Invite> inviteByHash(String hash) {
        return jdbc.query("select * from professional_invites where token_hash=?", (r, n) -> invite(r), hash).stream()
                .findFirst();
    }

    @Override
    public Optional<Invite> latestInvite(UUID professionalId) {
        return jdbc
                .query(
                        "select * from professional_invites where professional_id=? order by created_at desc, id desc",
                        (r, n) -> invite(r),
                        professionalId.toString())
                .stream()
                .findFirst();
    }

    @Override
    public void delivery(UUID inviteId, String status) {
        jdbc.update("update professional_invites set delivery_status=? where id=?", status, inviteId.toString());
    }

    @Override
    public boolean consumeInvite(UUID inviteId, Instant at) {
        return jdbc.update(
                        "update professional_invites set consumed_at=? where id=? and consumed_at is null and invalidated_at is null",
                        Timestamp.from(at),
                        inviteId.toString())
                == 1;
    }

    @Override
    public void event(Event event) {
        jdbc.update(
                "insert into professional_events(id,professional_id,occurred_at,actor_id,actor_role,operation,changed_fields,outcome) values(?,?,?,?,?,?,?,?)",
                event.id().toString(),
                event.professionalId().toString(),
                Timestamp.from(event.at()),
                event.actorId(),
                event.actorRole(),
                event.operation(),
                event.changedFields(),
                event.outcome());
    }

    @Override
    public List<Event> events(UUID professionalId) {
        return jdbc.query(
                "select * from professional_events where professional_id=? order by occurred_at desc, id desc",
                (r, n) -> new Event(
                        UUID.fromString(r.getString("id")),
                        UUID.fromString(r.getString("professional_id")),
                        r.getTimestamp("occurred_at").toInstant(),
                        r.getString("actor_id"),
                        r.getString("actor_role"),
                        r.getString("operation"),
                        r.getString("changed_fields"),
                        r.getString("outcome")),
                professionalId.toString());
    }

    private Professional professional(ResultSet r) throws SQLException {
        Professional p = new Professional();
        p.id = UUID.fromString(r.getString("id"));
        p.name = r.getString("name");
        p.cpf = r.getString("cpf");
        p.email = r.getString("email");
        p.phone = r.getString("phone") == null ? "" : r.getString("phone");
        p.role = r.getString("role");
        p.status = r.getString("status");
        p.crm = r.getString("crm") == null ? "" : r.getString("crm");
        p.crmUf = r.getString("crm_uf") == null ? "" : r.getString("crm_uf");
        p.specialty = r.getString("specialty") == null ? "" : r.getString("specialty");
        p.passwordHash = r.getString("password_hash");
        p.version = r.getLong("version");
        p.accessRevision = r.getLong("access_revision");
        p.createdAt = r.getTimestamp("created_at").toInstant();
        p.updatedAt = r.getTimestamp("updated_at").toInstant();
        return p;
    }

    private Invite invite(ResultSet r) throws SQLException {
        return new Invite(
                UUID.fromString(r.getString("id")),
                UUID.fromString(r.getString("professional_id")),
                r.getString("token_hash"),
                r.getString("recipient_email"),
                r.getTimestamp("created_at").toInstant(),
                r.getTimestamp("expires_at").toInstant(),
                instant(r, "consumed_at"),
                instant(r, "invalidated_at"),
                r.getString("delivery_status"));
    }

    private Instant instant(ResultSet r, String field) throws SQLException {
        Timestamp value = r.getTimestamp(field);
        return value == null ? null : value.toInstant();
    }

    private Timestamp timestamp(Instant value) {
        return value == null ? null : Timestamp.from(value);
    }
}
