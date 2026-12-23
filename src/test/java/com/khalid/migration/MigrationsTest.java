package com.khalid.migration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.khalid.support.IntegrationTest;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;

@IntegrationTest
class MigrationsTest {

    private static final OffsetDateTime NINE = OffsetDateTime.parse("2030-01-07T12:00:00Z");

    @Autowired
    JdbcClient jdbc;

    UUID barber;
    UUID otherBarber;
    UUID customer;
    UUID service;

    @BeforeEach
    void seed() {
        jdbc.sql("TRUNCATE appointments, services, refresh_tokens, user_roles, user_identities, users CASCADE")
                .update();
        barber = insertUser("barber@khalid.test");
        otherBarber = insertUser("other@khalid.test");
        customer = insertUser("customer@khalid.test");
        service = UUID.randomUUID();
        jdbc.sql("""
                INSERT INTO services (id, name, duration_minutes, price_cents)
                VALUES (:id, 'Corte', 30, 5000)
                """).param("id", service).update();
    }

    @Test
    void migrationsAplicadas() {
        Integer applied = jdbc.sql("SELECT count(*) FROM flyway_schema_history WHERE success")
                .query(Integer.class).single();
        assertThat(applied).isEqualTo(3);
    }

    @Test
    void sobreposicaoParaOMesmoBarbeiroViolaAExclusionConstraint() {
        insertAppointment(barber, NINE, NINE.plusMinutes(30), "SCHEDULED");

        assertThatThrownBy(() -> insertAppointment(barber, NINE.plusMinutes(15), NINE.plusMinutes(45), "SCHEDULED"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .satisfies(ex -> {
                    Throwable root = NestedExceptionUtils.getRootCause(ex);
                    assertThat(root).isInstanceOf(SQLException.class);
                    assertThat(((SQLException) root).getSQLState()).isEqualTo("23P01");
                });
    }

    @Test
    void intervalosAdjacentesSaoPermitidos() {
        insertAppointment(barber, NINE, NINE.plusMinutes(30), "SCHEDULED");

        assertThatCode(() -> insertAppointment(barber, NINE.plusMinutes(30), NINE.plusMinutes(60), "SCHEDULED"))
                .doesNotThrowAnyException();
    }

    @Test
    void barbeirosDiferentesPodemTerOMesmoHorario() {
        insertAppointment(barber, NINE, NINE.plusMinutes(30), "SCHEDULED");

        assertThatCode(() -> insertAppointment(otherBarber, NINE, NINE.plusMinutes(30), "SCHEDULED"))
                .doesNotThrowAnyException();
    }

    @Test
    void agendamentoCanceladoNaoBloqueiaOHorario() {
        insertAppointment(barber, NINE, NINE.plusMinutes(30), "CANCELLED");

        assertThatCode(() -> insertAppointment(barber, NINE, NINE.plusMinutes(30), "SCHEDULED"))
                .doesNotThrowAnyException();
    }

    @Test
    void fimAnteriorOuIgualAoInicioViolaOCheck() {
        assertThatThrownBy(() -> insertAppointment(barber, NINE, NINE, "SCHEDULED"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void statusForaDoEnumViolaOCheck() {
        assertThatThrownBy(() -> insertAppointment(barber, NINE, NINE.plusMinutes(30), "scheduled"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void updatedAtEAtualizadoPeloTrigger() {
        UUID id = insertAppointment(barber, NINE, NINE.plusMinutes(30), "SCHEDULED");
        OffsetDateTime before = jdbc.sql("SELECT updated_at FROM appointments WHERE id = :id")
                .param("id", id).query(OffsetDateTime.class).single();

        jdbc.sql("UPDATE appointments SET status = 'COMPLETED' WHERE id = :id").param("id", id).update();

        OffsetDateTime after = jdbc.sql("SELECT updated_at FROM appointments WHERE id = :id")
                .param("id", id).query(OffsetDateTime.class).single();
        assertThat(after).isAfter(before);
    }

    @Test
    void hashDeRefreshTokenEUnico() {
        insertRefreshToken(customer, "a".repeat(64));

        assertThatThrownBy(() -> insertRefreshToken(customer, "a".repeat(64)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private void insertRefreshToken(UUID userId, String hash) {
        jdbc.sql("""
                INSERT INTO refresh_tokens (id, user_id, token_hash, expires_at)
                VALUES (:id, :user, :hash, now() + interval '30 days')
                """)
                .param("id", UUID.randomUUID()).param("user", userId).param("hash", hash).update();
    }

    private UUID insertUser(String email) {
        UUID id = UUID.randomUUID();
        jdbc.sql("INSERT INTO users (id, email, full_name) VALUES (:id, :email, 'Teste')")
                .param("id", id).param("email", email).update();
        return id;
    }

    private UUID insertAppointment(UUID barberId, OffsetDateTime start, OffsetDateTime end, String status) {
        UUID id = UUID.randomUUID();
        jdbc.sql(
                """
                        INSERT INTO appointments (id, customer_id, barber_id, service_id, starts_at, ends_at, status, price_cents)
                        VALUES (:id, :customer, :barber, :service, :start, :end, :status, 5000)
                        """)
                .param("id", id)
                .param("customer", customer)
                .param("barber", barberId)
                .param("service", service)
                .param("start", start)
                .param("end", end)
                .param("status", status)
                .update();
        return id;
    }
}
