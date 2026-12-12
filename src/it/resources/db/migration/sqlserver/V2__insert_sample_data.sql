INSERT INTO app.table_one (id, subject, type, flag, label, ref_date, ref_time, created_at, updated_at)
VALUES (1, '11111111-2222-3333-4444-555555555555', 'SYSTEM_USER', 1, N'Primary System',
        '2026-08-16', '08:30:00', '2026-08-16T08:30:00', '2026-08-16T08:30:00+02:00'),
       (2, 'aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee', 'ADMIN_USER', 1, N'Admin User',
        '2026-08-15', '14:15:30', '2026-08-15T14:15:30', '2026-08-15T14:15:30+02:00'),
       (3, '99999999-8888-7777-6666-555555555555', 'GUEST_USER', 0, NULL,
        '2026-08-10', '18:45:00', '2026-08-10T18:45:00', '2026-08-10T18:45:00+02:00');


SET IDENTITY_INSERT app.table_two ON;

INSERT INTO app.table_two (id, id_table_one, code, amount, budget, ratio, json_txt, raw_bytes, doc)
VALUES (101, 1, 200, 123.4500, 9999.99, 1.5,
        N'{"role": "admin", "active": true}',
        0x48656C6C6F,
        0x01020304),
       (102, 2, 404, 0.0000, NULL, NULL, NULL, NULL, NULL);

SET IDENTITY_INSERT app.table_two OFF;


INSERT INTO app.table_three (id1, id2, note)
VALUES (1, 101, 'first link'),
       (2, 102, 'second link');


INSERT INTO app.table_to_be_ignored (id)
VALUES (10);
