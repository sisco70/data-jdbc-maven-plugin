CREATE TABLE table_one
(
    id       SMALLINT                       NOT NULL COMMENT 'Unique small integer identifier for the entity type.',
    type     VARCHAR(50)                    NOT NULL COMMENT 'Unique category name or classification type code.',
    flag     BOOLEAN                        NOT NULL COMMENT 'Boolean flag indicating active status.',
    priority ENUM('LOW', 'MEDIUM', 'HIGH')  NOT NULL COMMENT 'Priority level represented as an ENUM.',
    ref_year YEAR                           NOT NULL COMMENT 'Reference calendar year.',
    PRIMARY KEY (id),
    UNIQUE KEY table_one_unique (type)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COMMENT = 'Reference table storing classification types and system status flags.';


CREATE TABLE table_two
(
    id            BIGINT AUTO_INCREMENT NOT NULL COMMENT 'Auto-generated 64-bit primary key identifier.',
    unsigned_code INT UNSIGNED          NULL COMMENT 'Unsigned 32-bit status code.',
    big_counter   BIGINT UNSIGNED       NULL COMMENT 'Unsigned 64-bit counter.',
    json_data     JSON                  NULL COMMENT 'Dynamic JSON payload.',
    created_date  DATE                  NOT NULL COMMENT 'Creation calendar date.',
    created_time  TIME                  NOT NULL COMMENT 'Creation time without date.',
    created_at    DATETIME              NOT NULL COMMENT 'Creation timestamp without time zone.',
    updated_at    TIMESTAMP             NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT 'Last update UTC timestamp.',
    PRIMARY KEY (id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COMMENT = 'Main entity table storing numeric, JSON, and temporal fields.';


CREATE TABLE table_three
(
    id            INT            NOT NULL COMMENT 'Primary key identifier.',
    id_table_one  SMALLINT       NOT NULL COMMENT 'Foreign key to table_one.',
    id_table_two  BIGINT         NOT NULL COMMENT 'Foreign key to table_two.',
    price         DECIMAL(10, 4) NOT NULL COMMENT 'Exact decimal amount.',
    ratio         FLOAT          NULL COMMENT 'Single-precision floating-point ratio.',
    precise_ratio DOUBLE         NULL COMMENT 'Double-precision floating-point ratio.',
    single_bit    BIT(1)         NOT NULL COMMENT 'Single-bit boolean flag.',
    bit_mask      BIT(8)         NULL COMMENT 'Multi-bit binary mask.',
    raw_bytes     VARBINARY(64)  NULL COMMENT 'Short binary payload.',
    doc           BLOB           NULL COMMENT 'Binary document payload.',
    location      POINT          NULL COMMENT 'Spatial 2D point.',
    PRIMARY KEY (id),
    CONSTRAINT table_three_table_one_fk FOREIGN KEY (id_table_one) REFERENCES table_one (id),
    CONSTRAINT table_three_table_two_fk FOREIGN KEY (id_table_two) REFERENCES table_two (id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COMMENT = 'Metric and binary payload table for MySQL/MariaDB type mapping tests.';


CREATE TABLE table_four
(
    id1  SMALLINT    NOT NULL COMMENT 'First part of composite primary key.',
    id2  BIGINT      NOT NULL COMMENT 'Second part of composite primary key.',
    note VARCHAR(80) NULL COMMENT 'Optional note.',
    PRIMARY KEY (id1, id2),
    CONSTRAINT table_four_table_one_fk FOREIGN KEY (id1) REFERENCES table_one (id),
    CONSTRAINT table_four_table_two_fk FOREIGN KEY (id2) REFERENCES table_two (id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COMMENT = 'Junction table with composite primary key.';


CREATE TABLE table_to_be_ignored
(
    id SMALLINT NOT NULL COMMENT 'Internal identifier for excluded table.',
    PRIMARY KEY (id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COMMENT = 'Auxiliary table intended to be excluded from generation.';
