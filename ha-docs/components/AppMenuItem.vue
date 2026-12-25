<script setup>
const props = defineProps({ item: { type: Object, required: true }, level: { type: Number, default: 0 } });
const { expanded, toggle, navigate, current } = inject("sidebar");
const open = computed(() => expanded.value.has(props.item.key));
</script>

<template>
  <div class="group">
    <div class="row" :class="{ root: level === 0 }">
      <NuxtLink v-if="item.to" :to="item.to" :aria-current="current === item.to ? 'page' : undefined" @click="navigate">
        <v-icon v-if="!level" :icon="item.icon" size="19" />
        {{ item.title }}
      </NuxtLink>
      <button v-if="item.children.length" :aria-expanded="open" :aria-label="item.title + 'のメニュー'"
        :class="{ folder: !item.to }" @click="toggle(item.key)">
        <template v-if="!item.to">
          <v-icon v-if="!level" :icon="item.icon" size="19" />
          <span>{{ item.title }}</span>
        </template>
        <v-icon class="chevron" icon="mdi-chevron-down" size="18" />
      </button>
    </div>
    <div v-if="open && item.children.length" class="children">
      <AppMenuItem v-for="child in item.children" :key="child.key" :item="child" :level="level + 1" />
    </div>
  </div>
</template>

<style scoped>
.row, a, button { display: flex; align-items: center; gap: 8px; }
.row { color: var(--muted); gap: 0; }
.root { color: var(--ink); font-weight: 600; margin-top: 4px; }
a, button { padding: 7px 9px; min-height: 38px; border-radius: 8px; text-align: left; overflow-wrap: anywhere; }
a, .folder { flex: 1; min-width: 0; }
.chevron { margin-left: auto; transition: transform .18s; }
button[aria-expanded=true] .chevron { transform: rotate(180deg); }
.children { margin: 3px 0 10px 14px; border-left: 1px solid var(--border); padding-left: 5px; }
a:hover, button:hover, a[aria-current] { background: var(--tint); color: var(--primary); }
a[aria-current] { font-weight: 650; }
@media (max-width: 959px) { a, button { min-height: 44px; } }
</style>
