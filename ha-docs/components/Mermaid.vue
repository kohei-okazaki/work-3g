<template>
    <div ref="el" class="mermaid-diagram" role="img" aria-label="構成図・処理フロー" />
</template>
<script>
export default {
    name: 'Mermaid',
    emits: ['rendered', 'failed'],
    data() {
        return { renderVersion: 0 };
    },
    props: {
        code: String,
        naturalSize: {
            type: Boolean,
            default: false
        }
    },
    computed: {
        resolvedCode() {
            return this.code?.trim() || '';
        }
    },
    mounted() {
        this.render()
    },
    beforeUnmount() {
        this.renderVersion++;
    },
    watch: {
        '$vuetify.theme.name'() {
            this.render()
        },
        code() {
            this.render()
        },
        naturalSize() {
            this.render()
        }
    },
    methods: {
        async render() {
            const version = ++this.renderVersion;
            const el = this.$refs.el;
            if (!el) return;
            const code = this.resolvedCode;
            if (!code) {
                el.innerHTML = ''
                return
            }
            const id = 'mmd-' + Math.random().toString(36).slice(2);
            try {
                const { svg } = await this.$mermaid.render(id, code, this.$vuetify?.theme.current.dark);
                if (version !== this.renderVersion || this.$refs.el !== el) return;
                el.innerHTML = svg;
                if (this.naturalSize) {
                    const diagram = el.querySelector?.('svg');
                    const viewBox = diagram?.getAttribute('viewBox')?.trim();
                    const dimensions = viewBox ? viewBox.split(/[\s,]+/).map(Number) : [];
                    if (dimensions.length !== 4 || !dimensions.every(Number.isFinite)
                        || dimensions[2] <= 0 || dimensions[3] <= 0) return;
                    const [, , width, height] = dimensions;
                    diagram.setAttribute('width', String(width));
                    diagram.setAttribute('height', String(height));
                    diagram.style.width = `${width}px`;
                    diagram.style.height = `${height}px`;
                    diagram.style.maxWidth = 'none';
                    this.$emit('rendered', diagram);
                }
            } catch {
                if (version !== this.renderVersion || this.$refs.el !== el) return;
                el.innerHTML = '<p class="text-error" role="alert">図を描画できませんでした。</p>';
                this.$emit('failed');
            }
        }
    }
}
</script>
