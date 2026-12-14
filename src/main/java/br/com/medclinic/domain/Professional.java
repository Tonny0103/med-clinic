package br.com.medclinic.domain;

import java.time.Instant;
import java.util.UUID;

public class Professional {
    public UUID id = UUID.randomUUID();
    public String name = "";
    public String cpf = "";
    public String email = "";
    public String phone = "";
    public String role = "SECRETARIO";
    public String status = "ATIVO";
    public String crm = "";
    public String crmUf = "";
    public String specialty = "";
    public String passwordHash;
    public long version;
    public long accessRevision;
    public Instant createdAt;
    public Instant updatedAt;

    public Professional copy() {
        Professional p = new Professional();
        p.id = id;
        p.name = name;
        p.cpf = cpf;
        p.email = email;
        p.phone = phone;
        p.role = role;
        p.status = status;
        p.crm = crm;
        p.crmUf = crmUf;
        p.specialty = specialty;
        p.passwordHash = passwordHash;
        p.version = version;
        p.accessRevision = accessRevision;
        p.createdAt = createdAt;
        p.updatedAt = updatedAt;
        return p;
    }
}
