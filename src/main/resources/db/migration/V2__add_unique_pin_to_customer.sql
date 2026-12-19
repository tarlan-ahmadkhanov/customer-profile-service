ALTER TABLE customers
    ADD CONSTRAINT uq_customer_pin UNIQUE (pin);
