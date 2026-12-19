CREATE TABLE customers
(
    customer_id UUID PRIMARY KEY,
    pin         VARCHAR(7)   NOT NULL,
    first_name  VARCHAR(100) NOT NULL,
    last_name   VARCHAR(100) NOT NULL,
    email       VARCHAR(255) NOT NULL,
    status      VARCHAR(20)  NOT NULL,
    created_at  TIMESTAMP    NOT NULL,
    CONSTRAINT chk_customer_pin CHECK (pin ~ '^[A-Z0-9]{7}$'),
    CONSTRAINT chk_customer_status CHECK (status IN ('ACTIVE', 'INACTIVE'))
);

CREATE INDEX idx_customer_email ON customers (email);
