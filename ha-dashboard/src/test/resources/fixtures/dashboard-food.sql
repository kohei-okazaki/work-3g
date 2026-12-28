-- 検索と重量変更に使う架空の食品と成分
INSERT INTO FOOD_IMPORT_HISTORY
  (IMPORT_ID, REQUEST_ID, JOB_EXECUTION_ID, FILE_NAME, TARGET_DATE, SHA256, ENDED_AT, IMPORT_STATUS, READ_COUNT, INSERT_COUNT)
VALUES (71, 'food-screen', 71, 'fixture.xlsx', '2025-01-01', REPEAT('a',64), NOW(6), 'SUCCESS', 4, 4);
INSERT INTO FOOD_CATEGORY_MT VALUES
  ('01', '試験食品群', '試験版', '2025-01-01', '2025-01-02', 1,
    '出典：試験用成分表', 'https://example.test/foods');
INSERT INTO FOOD_MT VALUES
  ('01001', '01', '0001', '試験ごはん', '試験ごはん', '炊き', 100, 0, '試験用'),
  ('01002', '01', '0002', '試験ごはん', '試験ごはん', '焼き', 100, 0, NULL),
  ('01038', '01', '0003', '試験うどん', '試験うどん', '生', 100, 0, NULL),
  ('01039', '01', '0004', '試験うどん', '試験うどん', 'ゆで', 100, 0, NULL);
INSERT INTO NUTRIENT_MT VALUES
  ('ENERC_KCAL', 'エネルギー', 'kcal', 0, 1),
  ('FAT-', '脂質', 'g', 1, 2),
  ('FIB-', '食物繊維', 'g', 1, 3),
  ('PROT-', 'たんぱく質', 'g', 1, 4),
  ('CHOCDF-', '炭水化物', 'g', 1, 5);
INSERT INTO FOOD_NUTRITION_MT VALUES
  ('01001', 'ENERC_KCAL', 150, '150', 'VALUE', NULL, FALSE),
  ('01001', 'FAT-', NULL, 'Tr', 'TRACE', NULL, FALSE),
  ('01001', 'PROT-', 3, '3', 'VALUE', NULL, FALSE),
  ('01001', 'CHOCDF-', 32, '32', 'VALUE', NULL, FALSE),
  ('01001', 'FIB-', NULL, '-', 'UNMEASURED', NULL, FALSE),
  ('01002', 'ENERC_KCAL', 180, '180', 'VALUE', NULL, FALSE),
  ('01002', 'FAT-', 0.03, '(0.03)', 'ESTIMATED', NULL, FALSE),
  ('01002', 'PROT-', 4, '4', 'VALUE', NULL, FALSE),
  ('01002', 'CHOCDF-', 40, '40', 'VALUE', NULL, FALSE),
  ('01002', 'FIB-', 0, '0', 'ZERO', NULL, FALSE),
  ('01038', 'ENERC_KCAL', 230, '230', 'VALUE', NULL, FALSE),
  ('01038', 'FAT-', 0, '0', 'ZERO', NULL, FALSE),
  ('01038', 'PROT-', 6, '6', 'VALUE', NULL, FALSE),
  ('01038', 'CHOCDF-', 50, '50', 'VALUE', NULL, FALSE),
  ('01038', 'FIB-', NULL, 'Tr', 'TRACE', NULL, FALSE),
  ('01039', 'ENERC_KCAL', 95, '95', 'VALUE', NULL, FALSE),
  ('01039', 'FAT-', 0, '0', 'ZERO', NULL, FALSE),
  ('01039', 'PROT-', 2.5, '2.5', 'VALUE', NULL, FALSE),
  ('01039', 'CHOCDF-', 22.5, '22.5', 'VALUE', NULL, FALSE),
  ('01039', 'FIB-', 1.3, '(1.3)', 'ESTIMATED', NULL, FALSE);
