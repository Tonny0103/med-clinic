package br.com.medclinic.infrastructure;

import static org.assertj.core.api.Assertions.*;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.UUID;
import org.h2.tools.RunScript;
import org.junit.jupiter.api.Test;

class ProfessionalPersistenceTest {
    @Test
    void databaseReservesCpfEmailAndCrmUfEvenForInactiveProfessionals() throws Exception {
        try (var connection = DriverManager.getConnection(
                "jdbc:h2:mem:professional_uniqueness;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE", "sa", "")) {
            var resource = getClass().getResourceAsStream("/db/migration/V2__professionals.sql");
            assertThat(resource).isNotNull();
            try (var reader = new InputStreamReader(resource, StandardCharsets.UTF_8)) {
                RunScript.execute(connection, reader);
            }
            insert(connection, UUID.randomUUID(), "00000000191", "a@exemplo.test", "12345", "MT", "INATIVO");
            assertThatThrownBy(() -> insert(
                            connection, UUID.randomUUID(), "00000000191", "b@exemplo.test", "12346", "MT", "ATIVO"))
                    .isInstanceOf(SQLException.class);
            assertThatThrownBy(() -> insert(
                            connection, UUID.randomUUID(), "00000000192", "a@exemplo.test", "12346", "MT", "ATIVO"))
                    .isInstanceOf(SQLException.class);
            assertThatThrownBy(() -> insert(
                            connection, UUID.randomUUID(), "00000000193", "c@exemplo.test", "12345", "MT", "ATIVO"))
                    .isInstanceOf(SQLException.class);
            insert(connection, UUID.randomUUID(), "00000000194", "d@exemplo.test", "12345", "SP", "ATIVO");
        }
    }

    private void insert(
            java.sql.Connection connection, UUID id, String cpf, String email, String crm, String uf, String status)
            throws SQLException {
        try (var statement = connection.prepareStatement(
                "insert into professionals(id,name,name_normalized,cpf,email,email_normalized,role,status,crm,crm_normalized,crm_uf,specialty,version,access_revision,created_at,updated_at) values(?,?,?,?,?,?,?,?,?,?,?,?,?,?,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)")) {
            Object[] values = {
                id.toString(),
                "Pessoa fictícia",
                "pessoa ficticia",
                cpf,
                email,
                email,
                "MEDICO",
                status,
                crm,
                crm,
                uf,
                "Clínica geral",
                1L,
                1L
            };
            for (int i = 0; i < values.length; i++) statement.setObject(i + 1, values[i]);
            statement.executeUpdate();
        }
    }
}
