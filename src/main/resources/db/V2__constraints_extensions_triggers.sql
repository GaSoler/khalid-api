CREATE EXTENSION IF NOT EXISTS btree_gist;

-- users
ALTER TABLE users
    ADD CONSTRAINT uq_users_email UNIQUE (email);

-- user_identities
ALTER TABLE user_identities
    ADD CONSTRAINT fk_user_identities_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    ADD CONSTRAINT uq_user_identities_provider_sub UNIQUE (provider, provider_user_id),
    ADD CONSTRAINT ck_user_identities_provider CHECK (provider IN ('GOOGLE'));

-- user_roles
ALTER TABLE user_roles
    ADD CONSTRAINT fk_user_roles_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    ADD CONSTRAINT ck_user_roles_role CHECK (role IN ('CUSTOMER', 'BARBER', 'ADMIN'));

-- services (agendamento em intervalos de 30 min)
ALTER TABLE services
    ADD CONSTRAINT ck_services_duration CHECK (duration_minutes > 0 AND duration_minutes % 30 = 0),
    ADD CONSTRAINT ck_services_price CHECK (price_cents >= 0);

-- barber_availability
ALTER TABLE barber_availability
    ADD CONSTRAINT fk_barber_availability_barber FOREIGN KEY (barber_id) REFERENCES users (id) ON DELETE CASCADE,
    ADD CONSTRAINT ck_barber_availability_weekday CHECK (weekday BETWEEN 1 AND 7),
    ADD CONSTRAINT ck_barber_availability_time CHECK (end_time > start_time);

-- appointments
ALTER TABLE appointments
    ADD CONSTRAINT fk_appointments_customer FOREIGN KEY (customer_id) REFERENCES users (id),
    ADD CONSTRAINT fk_appointments_barber FOREIGN KEY (barber_id) REFERENCES users (id),
    ADD CONSTRAINT fk_appointments_service FOREIGN KEY (service_id) REFERENCES services (id),
    ADD CONSTRAINT ck_appointments_status CHECK (status IN ('SCHEDULED', 'COMPLETED', 'CANCELLED', 'NO_SHOW')),
    ADD CONSTRAINT ck_appointments_interval CHECK (ends_at > starts_at),
    ADD CONSTRAINT ck_appointments_price CHECK (price_cents >= 0);

-- Fonte da verdade contra dupla reserva: intervalo [) por barbeiro, ignorando cancelados.
-- A violação (SQLSTATE 23P01) vira 409 CONFLICT na camada web.
ALTER TABLE appointments
    ADD CONSTRAINT no_barber_overlap
    EXCLUDE USING gist (
        barber_id WITH =,
        tstzrange(starts_at, ends_at, '[)') WITH &&
    ) WHERE (status <> 'CANCELLED');

-- updated_at automático
CREATE FUNCTION set_updated_at() RETURNS trigger AS $$
BEGIN
    NEW.updated_at = now();
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_users_updated_at BEFORE UPDATE ON users
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();
CREATE TRIGGER trg_services_updated_at BEFORE UPDATE ON services
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();
CREATE TRIGGER trg_barber_availability_updated_at BEFORE UPDATE ON barber_availability
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();
CREATE TRIGGER trg_appointments_updated_at BEFORE UPDATE ON appointments
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();
