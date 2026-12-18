import assert from 'node:assert/strict';
import { readFile } from 'node:fs/promises';
import test from 'node:test';
import { parse } from 'vue/compiler-sfc';

test('DB変更手順から現行の実装規約と検証手順を参照できる', async () => {
    const page = new URL('../pages/wiki/dbMod/index.vue', import.meta.url);
    const { descriptor, errors } = parse(await readFile(page, 'utf8'));
    assert.deepEqual(errors, []);

    assert.doesNotMatch(descriptor.template.content, /\b(?:Example|GeneratedCriteria)\b/);

    const prefix = 'https://github.com/kohei-okazaki/work-3g/blob/HEAD/';
    const paths = new Set();
    for (const [, href] of descriptor.template.content.matchAll(/href="([^"]+)"/g)) {
        if (href.startsWith(prefix)) {
            paths.add(href.slice(prefix.length).split('#')[0]);
        }
    }
    for (const path of ['.agents/guidelines/database.md', 'ha-db/coverage.md']) {
        assert.ok(paths.has(path), path);
    }
    for (const path of paths) {
        await readFile(new URL('../../' + path, import.meta.url), 'utf8');
    }
});
