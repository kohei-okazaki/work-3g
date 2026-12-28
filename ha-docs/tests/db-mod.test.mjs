import assert from 'node:assert/strict';
import { readFile } from 'node:fs/promises';
import test from 'node:test';
import { parse } from 'vue/compiler-sfc';
import { defaultSource } from '../lib/navigation.mjs';

test('一般ユーザのテーブル一覧とSQL生成に使う物理名・列が定義書のDDLと一致する', async () => {
    const source = await readFile(new URL('../store/db.js', import.meta.url), 'utf8');
    const { state } = await import(`data:text/javascript;base64,${Buffer.from(source).toString('base64')}`);
    const users = state().tables.filter(table => table.logicalName === 'ユーザ情報');
    assert.deepEqual(users.map(table => table.physicalName), ['DASHBOARD_USER_INFO']);

    const { columns, physicalName } = users[0];
    const ddl = await readFile(new URL(`../db/ddl/${physicalName}.sql`, import.meta.url), 'utf8');
    assert.ok(ddl.includes(`CREATE TABLE IF NOT EXISTS ${physicalName} (`));
    const definitions = ddl.split('\n').map(line => line.trim()).filter(line => /^[A-Z_]+ /.test(line)
        && !line.startsWith('CREATE TABLE'));
    assert.deepEqual(definitions.map(line => line.split(' ')[0]), columns.map(column => column.physicalName));
    for (const [index, column] of columns.entries()) {
        const definition = definitions[index];
        const type = column.size ? `${column.type}(${column.size})` : column.type;
        assert.equal(definition.split(' ')[1], type, column.physicalName);
        assert.equal(definition.includes('NOT NULL'), column.notNull, column.physicalName);
        assert.equal(definition.includes('PRIMARY KEY'), column.primaryKey, column.physicalName);
        assert.equal(definition.includes('AUTO_INCREMENT'), column.sequence, column.physicalName);
    }
});

async function assertTableDefinitions(tables, migration, names) {
    for (const name of names) {
        const ddl = await readFile(new URL(`../db/ddl/${name}.sql`, import.meta.url), 'utf8');
        assert.ok(migration.replaceAll('\r', '').includes(ddl.trim().replaceAll('\r', '')), name);
        const { columns } = tables.find(table => table.physicalName === name);
        const defs = ddl.split('\n').filter(line => line.includes(' COMMENT ')).map(line => line.trim());
        assert.deepEqual(columns.map(column => column.physicalName), defs.map(line => line.split(' ')[0]));
        const keys = ddl.match(/PRIMARY KEY \(([^)]+)\)/)?.[1].split(', ') ?? [];
        for (const [i, column] of columns.entries()) {
            const definition = defs[i];
            // 運動記録の DDL は論理名に続けて「。標準種目はNULL」等の注記を持つ。
            const comment = definition.match(/COMMENT '([^']+)'/)[1];
            assert.equal(comment.split('。')[0], column.logicalName, column.physicalName);
            assert.equal(column.primaryKey, keys.includes(column.physicalName) || definition.includes('PRIMARY KEY'));
            assert.equal(column.notNull, definition.includes('NOT NULL'));
            assert.equal(column.sequence, definition.includes('AUTO_INCREMENT'));
            assert.equal(column.size ? `${column.type}(${column.size})` : column.type, definition.split(' ')[1]);
        }
    }
}

test('栄養摂取目標の複合主キーと列が Flyway と一致する', async () => {
    const source = await readFile(new URL('../store/db.js', import.meta.url), 'utf8');
    const { state } = await import(`data:text/javascript;base64,${Buffer.from(source).toString('base64')}`);
    const migration = await readFile(new URL(
        '../../ha-db/src/main/resources/db/migration/V1.0.14__nutrition_goal.sql', import.meta.url), 'utf8');
    await assertTableDefinitions(state().tables, migration, ['NUTRITION_GOAL']);
});

test('食事とよく利用する食品の4表が Flyway と一致する', async () => {
    const source = await readFile(new URL('../store/db.js', import.meta.url), 'utf8');
    const { state } = await import(`data:text/javascript;base64,${Buffer.from(source).toString('base64')}`);
    const migration = await readFile(new URL(
        '../../ha-db/src/main/resources/db/migration/V1.0.13__meal.sql', import.meta.url), 'utf8');
    await assertTableDefinitions(state().tables, migration, [
        'MEAL', 'MEAL_DETAIL', 'MEAL_NUTRITION', 'FAVORITE_FOOD',
    ]);
});

test('食品の7表と公開管理の初期行が Flyway と一致する', async () => {
    const source = await readFile(new URL('../store/db.js', import.meta.url), 'utf8');
    const { state } = await import(`data:text/javascript;base64,${Buffer.from(source).toString('base64')}`);
    const migration = await readFile(new URL(
        '../../ha-db/src/main/resources/db/migration/V1.0.11__food_master.sql', import.meta.url), 'utf8');
    const change = await readFile(new URL(
        '../../ha-db/src/main/resources/db/migration/V1.0.15__food_import_source.sql', import.meta.url), 'utf8');
    const constraint = change.match(/ALTER TABLE FOOD_IMPORT_HISTORY\s+DROP CHECK FOOD_IMPORT_HISTORY_chk_2,\s+DROP COLUMN S3_VERSION_ID,\s+ADD (CONSTRAINT CK_FOOD_IMPORT_SOURCE CHECK [^;]+);/);
    assert.ok(constraint);
    const refresh = await readFile(new URL(
        '../../ha-db/src/main/resources/db/migration/V1.0.16__food_full_refresh.sql', import.meta.url), 'utf8');
    assert.match(refresh, /ALTER TABLE FOOD_IMPORT_HISTORY DROP INDEX UK_FOOD_SUCCESS;/);
    assert.match(refresh, /ALTER TABLE FOOD_VERSION DROP INDEX UK_FOOD_REVISION;/);
    assert.doesNotMatch(refresh, /DROP INDEX UK_FOOD_CURRENT/);
    const updated = migration
        .replace(/^  UNIQUE KEY UK_FOOD_(SUCCESS|REVISION) [^\n]+\n/gm, '')
        .replace(/^  S3_VERSION_ID [^\n]+\n/m, '')
        .replace(/CHECK \(\(BUCKET_NAME IS NULL[^;]+?(?=,\s+CHECK \(SHA256)/, constraint[1]);
    assert.doesNotMatch(updated, /S3_VERSION_ID/);
    assert.ok(updated.includes(constraint[1]));
    await assertTableDefinitions(state().tables, updated, [
        'FOOD_IMPORT_HISTORY', 'FOOD_VERSION', 'FOOD_PUBLICATION', 'FOOD_CATEGORY_MT',
        'FOOD_MT', 'NUTRIENT_MT', 'FOOD_NUTRITION_MT',
    ]);
    const seed = await readFile(new URL('../db/dml/FOOD_PUBLICATION.sql', import.meta.url), 'utf8');
    assert.ok(migration.includes(seed.trim()));
});

test('運動記録の表・複合主キーとキーの権限を Flyway と照合する', async () => {
    const source = await readFile(new URL('../store/db.js', import.meta.url), 'utf8');
    const { state } = await import(`data:text/javascript;base64,${Buffer.from(source).toString('base64')}`);
    const { tables } = state();
    const migration = await readFile(new URL(
        '../../ha-db/src/main/resources/db/migration/V1.0.10__workout.sql', import.meta.url), 'utf8');
    await assertTableDefinitions(tables, migration, [
        'EXERCISE_CATEGORY_MT', 'EXERCISE_MT', 'WORKOUT', 'WORKOUT_EXERCISE', 'WORKOUT_SET',
    ]);
    const key = tables.find(table => table.physicalName === 'HEALTH_API_KEY');
    assert.equal(key.columns.find(column => column.physicalName === 'WORKOUT_ALLOWED').default, false);
    assert.match(migration, /ADD COLUMN WORKOUT_ALLOWED BOOLEAN NOT NULL DEFAULT FALSE/);
});

test('DB変更手順から現行の実装規約と検証手順を参照できる', async () => {
    const page = new URL('../pages/wiki/dbMod/index.vue', import.meta.url);
    const { descriptor, errors } = parse(await readFile(page, 'utf8'));
    assert.deepEqual(errors, []);

    assert.doesNotMatch(descriptor.template.content, /\b(?:Example|GeneratedCriteria)\b/);

    assert.equal(defaultSource, 'https://github.com/kohei-okazaki/work-3g/blob/HEAD/');
    assert.match(descriptor.scriptSetup.content, /import \{ defaultSource \} from "~\/lib\/navigation\.mjs"/);
    const paths = new Set();
    for (const [, href] of descriptor.template.content.matchAll(/:href="defaultSource \+ '([^']+)'"/g)) {
        paths.add(href.split('#')[0]);
    }
    for (const path of ['.agents/guidelines/database.md', 'ha-db/coverage.md']) {
        assert.ok(paths.has(path), path);
    }
    for (const path of paths) {
        await readFile(new URL('../../' + path, import.meta.url), 'utf8');
    }
});
