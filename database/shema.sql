CREATE TABLE users (
    id INT GENERATED ALWAYS AS IDENTITY,
    username VARCHAR(100),
    password_hash VARCHAR(200),
    name VARCHAR(20),
    vorname VARCHAR(20),
    personalnummer VARCHAR(50),
    wohnort VARCHAR(50),
    arbeit VARCHAR(50),
    arbeitsplatz VARCHAR(50),
    CONSTRAINT user_pk PRIMARY KEY (id)
);

CREATE TABLE payslips (
    id INT GENERATED ALWAYS AS IDENTITY,
    rolle VARCHAR(20),
    la_datum DATE,
    monatslohn NUMERIC(10,2),
    alter INT,
    anz_kinder INT,
    freiwillige_pk NUMERIC(5,2),
    user_id INT,
    CONSTRAINT payslip_pk PRIMARY KEY (id),
    CONSTRAINT user_fk FOREIGN KEY (user_id)
    REFERENCES users(id)
);