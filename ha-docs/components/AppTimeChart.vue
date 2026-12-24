<script setup>
defineProps({ timelines: { type: Array, required: true } });
</script>

<template>
  <section v-if="timelines.length">
    <h2>バッチ実行タイムチャート</h2>
    <ol>
      <li v-for="item in timelines" :key="item.name">
        <span>{{ item.date }}</span>
        <strong>{{ item.name }}</strong>
      </li>
    </ol>
    <NuxtLink to="/healthinfoapp/batch/list">バッチ一覧で起動引数と処理フローを確認する →</NuxtLink>
  </section>
</template>

<style scoped>
ol { list-style: none; margin: 24px 0 12px 8px; padding: 0; }
li {
  display: grid;
  position: relative;
  grid-template-columns: 180px 1fr;
  gap: 4px;
  padding: 0 0 28px 24px;
}
li:not(:last-child)::before {
  position: absolute;
  top: 14px;
  bottom: -14px;
  content: "";
  border-left: 2px solid var(--border);
}
li::after {
  content: "";
  position: absolute;
  top: 9px;
  left: -5px;
  width: 12px;
  height: 12px;
  border-radius: 50%;
  background: var(--primary);
  box-shadow: 0 0 0 5px var(--tint);
}
span { font-variant-numeric: tabular-nums; color: var(--muted); }
@media (max-width: 650px) {
  li { grid-template-columns: 1fr; }
}
</style>
