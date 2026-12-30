import assert from 'node:assert/strict';
import { readFile } from 'node:fs/promises';
import { join } from 'node:path';
import test from 'node:test';
import { marked } from 'marked';
import { parse } from 'vue/compiler-sfc';
import { collectContentPages, docsRoot } from '../lib/content-inventory.mjs';
import { renderDiagram } from '../lib/mermaid.mjs';

const source = await readFile(new URL('../components/Mermaid.vue', import.meta.url), 'utf8');
const { descriptor } = parse(source);
const { default: component } = await import(`data:text/javascript;base64,${Buffer.from(descriptor.script.content).toString('base64')}`);

test('公開する図はライト・ダークの両方で警告なく SVG に変換できる', async () => {
    let count = 0;
    for (const { file, fromRoot } of collectContentPages()) {
        const text = await readFile(join(docsRoot, fromRoot ? '' : 'content', file), 'utf8');
        if (!/mermaid/i.test(text)) continue;
        const diagrams = [];
        marked.walkTokens(marked.lexer(text), token => {
            if (token.type === 'code' && token.lang?.toLowerCase() === 'mermaid') diagrams.push(token.text);
        });
        for (const [index, diagram] of diagrams.entries()) {
            count++;
            for (const dark of [false, true]) {
                const label = `${file} #${index + 1} (${dark ? 'dark' : 'light'})`;
                const { svg, warnings } = await renderDiagram('diagram-' + count, diagram, dark);
                assert.deepEqual(warnings, [], label);
                assert.match(svg, /<svg\b[^>]*\bviewBox=/, label);
                assert.doesNotMatch(svg, /<script\b|\son[a-z]+\s*=/i, label);
            }
        }
    }
    assert.ok(count > 0);
});

function setup() {
    const pending = [];
    const rendered = [];
    const el = { innerHTML: '' };
    const instance = {
        ...component.data(),
        $emit: (event, svg) => rendered.push([event, svg]),
        $refs: { el },
        naturalSize: false,
        resolvedCode: 'graph TB\na-->b',
        $mermaid: {
            render: () => new Promise((resolve, reject) => pending.push({ resolve, reject })),
        },
    };
    return { instance, el, pending, rendered, render: () => component.methods.render.call(instance) };
}

test('renders with the current theme and discards a late result from the previous theme', async () => {
    const { instance, render, el } = setup();
    const calls = [];
    instance.$vuetify = { theme: { current: { dark: false } } };
    instance.$mermaid.render = (_, code, dark) =>
        new Promise(resolve => calls.push({ code, dark, resolve }));
    instance.render = render;
    const first = render();
    instance.$vuetify.theme.current.dark = true;
    component.watch['$vuetify.theme.name'].call(instance);
    assert.deepEqual(calls.map(call => call.dark), [false, true]);
    assert.equal(calls[1].code, instance.resolvedCode);
    calls[1].resolve({ svg: '<svg>dark</svg>' });
    calls[0].resolve({ svg: '<svg>light</svg>' });
    await first;
    assert.equal(el.innerHTML, '<svg>dark</svg>');
});

test('renders a completed diagram', async () => {
    const { el, pending, render } = setup();
    const task = render();
    pending[0].resolve({ svg: '<svg>diagram</svg>' });
    await task;
    assert.equal(el.innerHTML, '<svg>diagram</svg>');
});

test('ignores a completed render after navigating away', async () => {
    const { instance, el, pending, render } = setup();
    const task = render();
    component.beforeUnmount.call(instance);
    instance.$refs.el = null;
    pending[0].resolve({ svg: '<svg>old</svg>' });
    await assert.doesNotReject(task);
    assert.equal(el.innerHTML, '');
});

test('ignores a rejected render after navigating away', async () => {
    const { instance, el, pending, render } = setup();
    const task = render();
    component.beforeUnmount.call(instance);
    instance.$refs.el = null;
    pending[0].reject(new Error('render failed'));
    await assert.doesNotReject(task);
    assert.equal(el.innerHTML, '');
});

test('an older render cannot overwrite a newer diagram', async () => {
    const { instance, el, pending, render } = setup();
    const first = render();
    instance.resolvedCode = 'graph TB\nx-->y';
    const second = render();
    pending[1].resolve({ svg: '<svg>new</svg>' });
    await second;
    pending[0].resolve({ svg: '<svg>old</svg>' });
    await first;
    assert.equal(el.innerHTML, '<svg>new</svg>');
});

test('clearing the diagram invalidates an unfinished render', async () => {
    const { instance, el, pending, render } = setup();
    el.innerHTML = '<svg>previous</svg>';
    const task = render();
    instance.resolvedCode = '';
    await render();
    assert.equal(el.innerHTML, '');
    pending[0].resolve({ svg: '<svg>old</svg>' });
    await task;
    assert.equal(el.innerHTML, '');
});

function createSvg(viewBox) {
    const attributes = new Map([['width', '100%']]);
    if (viewBox !== null) attributes.set('viewBox', viewBox);
    return {
        attributes,
        style: { maxWidth: '940.5px' },
        getAttribute: (name) => attributes.get(name) ?? null,
        setAttribute: (name, value) => attributes.set(name, value),
    };
}

test('natural size preserves viewBox dimensions and removes responsive scaling', async () => {
    const { instance, el, pending, render, rendered } = setup();
    const diagram = createSvg('-8 -8 940.5 1280');
    instance.naturalSize = true;
    el.querySelector = (selector) => {
        assert.equal(selector, 'svg');
        assert.equal(el.innerHTML, '<svg>diagram</svg>');
        return diagram;
    };
    const task = render();
    pending[0].resolve({ svg: '<svg>diagram</svg>' });
    await task;
    assert.deepEqual(rendered, [['rendered', diagram]]);
    assert.equal(diagram.attributes.get('width'), '940.5');
    assert.equal(diagram.attributes.get('height'), '1280');
    assert.deepEqual(diagram.style, {
        width: '940.5px',
        height: '1280px',
        maxWidth: 'none',
    });
});

test('responsive mode does not inspect or resize the rendered SVG', async () => {
    const { el, pending, render } = setup();
    let inspected = false;
    el.querySelector = () => { inspected = true; };
    const svg = '<svg width="100%" style="max-width: 940.5px">diagram</svg>';
    const task = render();
    pending[0].resolve({ svg });
    await task;
    assert.equal(inspected, false);
    assert.equal(el.innerHTML, svg);
});

test('natural size safely leaves missing or invalid viewBoxes unchanged', async () => {
    const cases = [
        null,
        createSvg(null),
        createSvg(''),
        createSvg('0 0 invalid 100'),
        createSvg('0 0 0 100'),
        createSvg('0 0 100 -1'),
        createSvg('0 0 Infinity 100'),
        createSvg('0 0 100 200 300'),
    ];
    for (const diagram of cases) {
        const { instance, el, pending, render } = setup();
        instance.naturalSize = true;
        el.querySelector = () => diagram;
        const task = render();
        pending[0].resolve({ svg: '<svg>diagram</svg>' });
        await assert.doesNotReject(task);
        assert.equal(el.innerHTML, '<svg>diagram</svg>');
        if (diagram) {
            assert.equal(diagram.attributes.get('width'), '100%');
            assert.equal(diagram.attributes.has('height'), false);
            assert.deepEqual(diagram.style, { maxWidth: '940.5px' });
        }
    }
});
