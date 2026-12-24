<script setup>
defineProps({ items: { type: Array, required: true }, active: String });
const expanded = ref(false);

async function jump(id) {
  expanded.value = false;
  await nextTick();
  const heading = document.getElementById(id);
  heading?.focus({ preventScroll: true });
  heading?.scrollIntoView({ block: "start" });
}
</script>

<template>
  <nav aria-label="このページの内容" class="toc">
    <div class="toc-label">このページの内容</div>
    <button :aria-expanded="expanded" aria-controls="page-sections" @click="expanded = !expanded">
      <v-icon icon="mdi-format-list-bulleted" size="19" />
      このページの内容
      <v-icon :icon="expanded ? 'mdi-chevron-up' : 'mdi-chevron-down'" size="18" />
    </button>
    <div id="page-sections" :class="{ expanded }">
      <a
        v-for="item in items"
        :key="item.id"
        :href="'#' + item.id"
        :class="{ child: item.level === 3 }"
        :aria-current="item.id === active ? 'location' : undefined"
        @click="jump(item.id)"
      >{{ item.title }}</a>
    </div>
  </nav>
</template>

<style scoped>
.toc {
  align-self: start;
  background: var(--subtle);
  border-radius: 10px;
  font-size: 14px;
  margin-bottom: 28px;
}
.toc-label, #page-sections:not(.expanded) { display: none; }
button {
  display: flex;
  width: 100%;
  align-items: center;
  gap: 8px;
  min-height: 46px;
  padding-inline: 14px;
  font-weight: 600;
}
button .v-icon:last-child { margin-left: auto; }
.toc a {
  display: block;
  border-left: 2px solid var(--border);
  color: var(--muted);
  line-height: 1.6;
  padding: 10px 14px;
}
.toc a.child { padding-left: 26px; }
.toc a:hover, .toc a[aria-current] { color: var(--primary); }
.toc a[aria-current] { border-color: currentColor; font-weight: 600; }
@media (min-width: 1280px) {
  .toc {
    position: sticky;
    top: calc(var(--header) + 36px);
    max-height: calc(100dvh - var(--header) - 62px);
    overflow: auto;
    font-size: 13px;
    background: none;
    border-radius: 0;
  }
  button { display: none; }
  .toc-label, #page-sections:not(.expanded) { display: block; }
  .toc-label { margin-bottom: 12px; font-weight: 700; font-size: 14px; }
  .toc a { padding-block: 6px; }
}
</style>
