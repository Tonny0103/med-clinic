CREATE TABLE professionals (
    id VARCHAR(36) PRIMARY KEY,
    name VARCHAR(160) NOT NULL,
    name_normalized VARCHAR(160) NOT NULL,
    cpf VARCHAR(11) NOT NULL UNIQUE,
    email VARCHAR(254) NOT NULL,
    email_normalized VARCHAR(254) NOT NULL UNIQUE,
    phone VARCHAR(30),
    role VARCHAR(12) NOT NULL CHECK (role IN ('MEDICO', 'SECRETARIO')),
    status VARCHAR(12) NOT NULL CHECK (status IN ('ATIVO', 'INATIVO')),
    crm VARCHAR(12),
    crm_normalized VARCHAR(12),
    crm_uf VARCHAR(2),
    specialty VARCHAR(120),
    password_hash VARCHAR(100),
    version BIGINT NOT NULL,
    access_revision BIGINT NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT professional_doctor_fields CHECK (
        (role = 'MEDICO' AND crm IS NOT NULL AND crm_normalized IS NOT NULL
            AND crm_uf IS NOT NULL AND specialty IS NOT NULL)
        OR (role = 'SECRETARIO' AND crm IS NULL AND crm_normalized IS NULL
            AND crm_uf IS NULL AND specialty IS NULL)
    ),
    CONSTRAINT professional_crm_uf UNIQUE (crm_normalized, crm_uf)
);
CREATE INDEX professional_search ON professionals(name_normalized, role, status);

CREATE TABLE professional_invites (
    id VARCHAR(36) PRIMARY KEY,
    professional_id VARCHAR(36) NOT NULL REFERENCES professionals(id),
    token_hash VARCHAR(64) NOT NULL UNIQUE,
    recipient_email VARCHAR(254) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    consumed_at TIMESTAMP WITH TIME ZONE,
    invalidated_at TIMESTAMP WITH TIME ZONE,
    delivery_status VARCHAR(12) NOT NULL CHECK (delivery_status IN ('PENDENTE', 'ENVIADO', 'FALHOU'))
);
CREATE INDEX professional_invites_by_professional ON professional_invites(professional_id, created_at);

CREATE TABLE professional_events (
    id VARCHAR(36) PRIMARY KEY,
    professional_id VARCHAR(36) NOT NULL REFERENCES professionals(id),
    occurred_at TIMESTAMP WITH TIME ZONE NOT NULL,
    actor_id VARCHAR(100) NOT NULL,
    actor_role VARCHAR(20) NOT NULL,
    operation VARCHAR(50) NOT NULL,
    changed_fields VARCHAR(500) NOT NULL,
    outcome VARCHAR(20) NOT NULL
);
CREATE INDEX professional_events_by_professional ON professional_events(professional_id, occurred_at);
