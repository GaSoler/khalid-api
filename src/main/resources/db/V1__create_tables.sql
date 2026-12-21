CREATE TABLE users (
    id          uuid         PRIMARY KEY,
    email       varchar(320) NOT NULL,
    full_name   varchar(200) NOT NULL,
    avatar_url  text,
    created_at  timestamptz  NOT NULL DEFAULT now(),
    updated_at  timestamptz  NOT NULL DEFAULT now()
);

CREATE TABLE user_identities (
    id               uuid         PRIMARY KEY,
    user_id          uuid         NOT NULL,
    provider         varchar(20)  NOT NULL,
    provider_user_id varchar(255) NOT NULL,
    created_at       timestamptz  NOT NULL DEFAULT now()
);
CREATE INDEX ix_user_identities_user_id ON user_identities (user_id);

CREATE TABLE user_roles (
    user_id uuid        NOT NULL,
    role    varchar(20) NOT NULL,
    PRIMARY KEY (user_id, role)
);

CREATE TABLE services (
    id               uuid         PRIMARY KEY,
    name             varchar(120) NOT NULL,
    description      text,
    duration_minutes integer      NOT NULL,
    price_cents      integer      NOT NULL,
    active           boolean      NOT NULL DEFAULT true,
    created_at       timestamptz  NOT NULL DEFAULT now(),
    updated_at       timestamptz  NOT NULL DEFAULT now()
);

-- Vários blocos por dia são permitidos (sem unique em barber_id + weekday).
-- weekday segue ISO-8601 (1 = segunda ... 7 = domingo); horários em horário local de negócio.
CREATE TABLE barber_availability (
    id         uuid        PRIMARY KEY,
    barber_id  uuid        NOT NULL,
    weekday    smallint    NOT NULL,
    start_time time        NOT NULL,
    end_time   time        NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_barber_availability_barber_weekday ON barber_availability (barber_id, weekday);

CREATE TABLE appointments (
    id          uuid        PRIMARY KEY,
    customer_id uuid        NOT NULL,
    barber_id   uuid        NOT NULL,
    service_id  uuid        NOT NULL,
    starts_at   timestamptz NOT NULL,
    ends_at     timestamptz NOT NULL,
    status      varchar(20) NOT NULL DEFAULT 'SCHEDULED',
    price_cents integer     NOT NULL,
    version     bigint      NOT NULL DEFAULT 0,
    created_at  timestamptz NOT NULL DEFAULT now(),
    updated_at  timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_appointments_barber_active
    ON appointments (barber_id, starts_at, ends_at)
    WHERE status <> 'CANCELLED';
CREATE INDEX ix_appointments_customer_starts ON appointments (customer_id, starts_at);
