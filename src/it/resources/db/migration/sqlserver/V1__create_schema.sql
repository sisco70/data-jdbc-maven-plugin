CREATE TABLE app.table_one
(
    id          SMALLINT         NOT NULL,
    subject     UNIQUEIDENTIFIER NOT NULL,
    type        VARCHAR(50)      NOT NULL,
    flag        BIT              NOT NULL,
    label       NVARCHAR(80)     NULL,
    ref_date    DATE             NOT NULL,
    ref_time    TIME(0)          NOT NULL,
    created_at  DATETIME2(0)     NOT NULL,
    updated_at  DATETIMEOFFSET   NOT NULL,
    CONSTRAINT table_one_pk PRIMARY KEY (id),
    CONSTRAINT table_one_unique UNIQUE (type)
);


CREATE TABLE app.table_two
(
    id            BIGINT IDENTITY(1, 1) NOT NULL,
    id_table_one  SMALLINT              NOT NULL,
    code          INT                   NULL,
    amount        DECIMAL(10, 4)        NOT NULL,
    budget        MONEY                 NULL,
    ratio         FLOAT                 NULL,
    json_txt      NVARCHAR(MAX)         NULL,
    raw_bytes     VARBINARY(64)         NULL,
    doc           VARBINARY(MAX)        NULL,
    CONSTRAINT table_two_pk PRIMARY KEY (id),
    CONSTRAINT table_two_table_one_fk FOREIGN KEY (id_table_one) REFERENCES app.table_one (id),
    CONSTRAINT table_two_json_chk CHECK (ISJSON(json_txt) = 1)
);


CREATE TABLE app.table_three
(
    id1  SMALLINT    NOT NULL,
    id2  BIGINT      NOT NULL,
    note VARCHAR(80) NULL,
    CONSTRAINT table_three_pk PRIMARY KEY (id1, id2),
    CONSTRAINT table_three_table_one_fk FOREIGN KEY (id1) REFERENCES app.table_one (id),
    CONSTRAINT table_three_table_two_fk FOREIGN KEY (id2) REFERENCES app.table_two (id)
);


CREATE TABLE app.table_to_be_ignored
(
    id SMALLINT NOT NULL,
    CONSTRAINT table_to_be_ignored_pk PRIMARY KEY (id)
);
