INSERT INTO table_one (id, type, active_flag, label, ref_date, created_at, updated_at)
VALUES (1, 'SYSTEM_USER', 1, N'Primary System',
        TO_DATE('2026-08-16', 'YYYY-MM-DD'),
        TO_TIMESTAMP('2026-08-16 08:30:00', 'YYYY-MM-DD HH24:MI:SS'),
        TO_TIMESTAMP_TZ('2026-08-16 08:30:00 +02:00', 'YYYY-MM-DD HH24:MI:SS TZH:TZM'));

INSERT INTO table_one (id, type, active_flag, label, ref_date, created_at, updated_at)
VALUES (2, 'ADMIN_USER', 1, N'Admin User',
        TO_DATE('2026-08-15', 'YYYY-MM-DD'),
        TO_TIMESTAMP('2026-08-15 14:15:30', 'YYYY-MM-DD HH24:MI:SS'),
        TO_TIMESTAMP_TZ('2026-08-15 14:15:30 +02:00', 'YYYY-MM-DD HH24:MI:SS TZH:TZM'));

INSERT INTO table_one (id, type, active_flag, label, ref_date, created_at, updated_at)
VALUES (3, 'GUEST_USER', 0, NULL,
        TO_DATE('2026-08-10', 'YYYY-MM-DD'),
        TO_TIMESTAMP('2026-08-10 18:45:00', 'YYYY-MM-DD HH24:MI:SS'),
        TO_TIMESTAMP_TZ('2026-08-10 18:45:00 +02:00', 'YYYY-MM-DD HH24:MI:SS TZH:TZM'));


INSERT INTO table_two (id, id_table_one, small_code, amount, huge_counter, notes, json_txt, raw_bytes, doc)
VALUES (101, 1, 200, 123.4500, 12345678901234567890,
        'Detailed CLOB notes',
        '{"role": "admin", "active": true}',
        HEXTORAW('48656C6C6F'),
        HEXTORAW('01020304'));

INSERT INTO table_two (id, id_table_one, small_code, amount, huge_counter, notes, json_txt, raw_bytes, doc)
VALUES (102, 2, 404, 0.0000, NULL, NULL, NULL, NULL, NULL);


INSERT INTO table_three (id1, id2, note)
VALUES (1, 101, 'first link');

INSERT INTO table_three (id1, id2, note)
VALUES (2, 102, 'second link');


INSERT INTO table_to_be_ignored (id)
VALUES (10);
