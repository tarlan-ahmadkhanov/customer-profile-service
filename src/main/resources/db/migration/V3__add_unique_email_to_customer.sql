ALTER TABLE customers
    ADD CONSTRAINT uq_customer_email UNIQUE (email);

-- Уникальное ограничение создаёт собственный индекс, обычный индекс по email больше не нужен
DROP INDEX idx_customer_email;
