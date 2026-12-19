-- Pin становится необязательным. UNIQUE (pin) и CHECK на формат остаются:
-- PostgreSQL допускает любое количество NULL в уникальной колонке,
-- а CHECK на NULL не срабатывает.
ALTER TABLE customers
    ALTER COLUMN pin DROP NOT NULL;
