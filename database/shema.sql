CREATE TABLE users (
    id INT GENERATED ALWAYS AS IDENTITY,
    username VARCHAR(100) NOT NULL,
    password_hash VARCHAR(200) NOT NULL,
    name VARCHAR(20), -- optional
    vorname VARCHAR(20), -- optional
    personalnummer VARCHAR(50), -- optional
    wohnort VARCHAR(50), -- optional
    arbeit VARCHAR(50), -- optional
    arbeitsplatz VARCHAR(50), -- optional
    CONSTRAINT user_pk PRIMARY KEY (id),
    CONSTRAINT username_un UNIQUE (username)
);

CREATE TABLE payslips (
    id INT GENERATED ALWAYS AS IDENTITY,
    rolle VARCHAR(20) NOT NULL, 
    la_datum DATE NOT NULL,
    monatslohn NUMERIC(10,2) NOT NULL,
    alter INT,
    anz_kinder INT,
    freiwillige_pk NUMERIC(5,2), -- optional
    user_id INT,
    CONSTRAINT payslip_pk PRIMARY KEY (id),
    CONSTRAINT user_fk FOREIGN KEY (user_id)
    REFERENCES users(id)
);