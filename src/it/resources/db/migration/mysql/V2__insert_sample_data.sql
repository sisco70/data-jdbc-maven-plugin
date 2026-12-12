INSERT INTO table_one (id, type, flag, priority, ref_year)
VALUES (1, 'SYSTEM_USER', TRUE, 'HIGH', 2026),
       (2, 'ADMIN_USER', TRUE, 'MEDIUM', 2025),
       (3, 'GUEST_USER', FALSE, 'LOW', 2024);


INSERT INTO table_two (id, unsigned_code, big_counter, json_data, created_date, created_time, created_at, updated_at)
VALUES (101, 3000000000, 18446744073709551615,
        '{"role": "admin", "active": true}',
        '2026-08-16', '08:30:00', '2026-08-16 08:30:00', '2028-12-31 22:59:59'),
       (102, 404, 42,
        '{"role": "operator", "retry_count": 3}',
        '2026-08-15', '14:15:30', '2026-08-15 14:15:30', '2026-08-15 14:15:30'),
       (103, NULL, NULL, NULL,
        '2026-08-10', '18:45:00', '2026-08-10 18:45:00', '2026-08-10 18:45:00');


INSERT INTO table_three (id, id_table_one, id_table_two, price, ratio, precise_ratio, single_bit, bit_mask, raw_bytes, doc, location)
VALUES (1, 1, 101, 123.4500, 1.5, 98765.4321, b'1', b'10101010', X'48656C6C6F', X'01020304', ST_GeomFromText('POINT(1 2)')),
       (2, 2, 102, 0.0000, NULL, NULL, b'0', NULL, NULL, NULL, NULL);


INSERT INTO table_four (id1, id2, note)
VALUES (1, 101, 'first link'),
       (2, 102, 'second link');


INSERT INTO table_to_be_ignored (id)
VALUES (10),
       (20);
