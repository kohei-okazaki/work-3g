<template>
  <v-card class="monthly-graph" :aria-busy="graph.loading">
    <header>
      <h3>{{ graph.title }}</h3>
      <span>{{ graph.basis }}基準</span>
    </header>
    <div class="month-controls">
      <v-btn
        icon="mdi-chevron-left" size="small" variant="text" aria-label="前月"
        :disabled="graph.month === '1000-01'" @click="shiftMonth(-1)"
      />
      <input
        type="month" min="1000-01" max="9999-12"
        :aria-label="graph.title + 'の対象年月'"
        :value="graph.month" @change="selectMonth($event.target)"
      >
      <v-btn
        icon="mdi-chevron-right" size="small" variant="text" aria-label="翌月"
        :disabled="graph.month === '9999-12'" @click="shiftMonth(1)"
      />
    </div>
    <TopSectionStatus
      v-if="graph.loading || graph.failed"
      class="status"
      :loading="graph.loading"
      @retry="$emit('get-graph', graph.month)"
    />
    <template v-else>
      <div class="reading" aria-live="polite">
        <span v-if="selected">
          {{ selected.date }}　
          <strong :class="'text-' + graph.color">{{ formatCount(selected.count) }}</strong>
        </span>
        <span v-else-if="futureDays === days.length">未到来の月です</span>
        <span v-else>月計　<strong :class="'text-' + graph.color">{{ formatCount(total) }}</strong></span>
        <span v-if="futureDays" class="future-key">未到来</span>
      </div>
      <div class="plot">
        <div v-if="futureDays" class="future" :style="{ width: futureDays / days.length * 100 + '%' }" />
        <v-sparkline
          v-if="total > 0"
          type="bar" interactive
          :aria-label="graph.title + '。左右キーで日別の値を確認できます'"
          :model-value="values"
          :color="graph.color"
          :line-width="7"
          :smooth="1.5"
          preserveAspectRatio="none"
          @update:current-index="active = $event"
        />
        <span v-else-if="futureDays < days.length" class="empty">対象期間は0{{ graph.unit }}です</span>
      </div>
      <div class="axis" aria-hidden="true">
        <span v-for="day in [1, 5, 10, 15, 20, 25, days.length]" :key="day"
          :style="{ left: (day - 0.5) / days.length * 100 + '%' }">{{ day }}</span>
      </div>
      <details>
        <summary>日別データ</summary>
        <div class="daily-data" tabindex="0">
          <table :aria-label="graph.title + 'の日別データ'">
            <thead><tr><th scope="col">{{ graph.basis }}</th><th scope="col">{{ graph.title }}</th></tr></thead>
            <tbody>
              <tr v-for="day in days" :key="day.date">
                <th scope="row">{{ day.date }}</th><td>{{ formatCount(day.count) }}</td>
              </tr>
            </tbody>
          </table>
        </div>
      </details>
    </template>
  </v-card>
</template>

<script setup>
import { computed, ref, watch } from "vue";

const props = defineProps({ graph: { type: Object, required: true } });
const emit = defineEmits(["get-graph"]);
const active = ref(null);
watch(() => props.graph.data, () => { active.value = null; });

function shiftMonth(step) {
  // 月末に操作しても別の月に繰り上がらないよう必ず1日から移動する。
  const date = new Date(props.graph.month + "-01T00:00:00Z");
  date.setUTCMonth(date.getUTCMonth() + step);
  emit("get-graph", date.toISOString().slice(0, 7));
}

function selectMonth(input) {
  if (!/^[1-9]\d{3}-(0[1-9]|1[0-2])$/.test(input.value)) {
    input.value = props.graph.month;
    return;
  }
  if (input.value !== props.graph.month) emit("get-graph", input.value);
}

// API は件数のある日だけを返す。日本時間でまだ訪れていない日は表でも0としない。
const days = computed(() => {
  const { data, month, today } = props.graph;
  const counts = new Map(data.map(row => [row.date, row.count]));
  const [year, number] = month.split("-");
  const length = new Date(Date.UTC(Number(year), Number(number), 0)).getUTCDate();
  return Array.from({ length }, (_, index) => {
    const date = `${year}/${number}/${String(index + 1).padStart(2, "0")}`;
    return { date, count: date > today ? null : counts.get(date) ?? 0 };
  });
});
const values = computed(() => days.value.map(day => day.count ?? 0));
const total = computed(() => values.value.reduce((sum, count) => sum + count, 0));
const futureDays = computed(() => days.value.filter(day => day.count === null).length);
const selected = computed(() => days.value[active.value]);
const formatCount = count => count === null ? "未到来" : count.toLocaleString("ja-JP") + props.graph.unit;
</script>

<style scoped>
.monthly-graph { padding: 16px; }
header, .month-controls, .reading {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 4px;
}
h3 { margin: 0; font-size: 15px; }
header span, .axis, .empty, .future-key {
  font-size: 12px;
  color: rgb(var(--v-theme-on-surface-variant));
}
.month-controls { margin: 10px 0 6px; }
input {
  color: inherit;
  background: rgb(var(--v-theme-surface));
  padding: 4px 8px;
  border: 1px solid rgb(var(--v-theme-border));
  border-radius: 6px;
  font-weight: 600;
  width: 150px;
  max-width: 100%;
}
.v-theme--dark input { color-scheme: dark; }
.status { min-height: 206px; }
.reading { margin-bottom: 8px; min-height: 27px; font-size: 13px; }
.reading strong { font-size: 17px; font-variant-numeric: tabular-nums; }
.plot {
  position: relative;
  display: grid;
  place-items: center;
  height: 100px;
  border-bottom: 1px solid rgb(var(--v-theme-border));
  background: linear-gradient(to bottom, rgb(var(--v-theme-border)) 1px, transparent 1px) 0 0 / 100% 50%;
}
.plot :deep(svg) {
  width: 100%;
  height: 100%;
  cursor: crosshair;
}
.future, .future-key::before {
  background: repeating-linear-gradient(135deg, rgb(var(--v-theme-border)) 0 2px, transparent 2px 5px);
}
.future {
  position: absolute;
  inset: 0 0 0 auto;
  pointer-events: none;
}
.future-key::before {
  display: inline-block;
  content: "";
  width: 14px;
  height: 12px;
  margin-right: 5px;
  vertical-align: middle;
}
.empty { z-index: 1; background: rgb(var(--v-theme-surface)); padding: 4px 8px; }
.axis { position: relative; height: 28px; }
.axis span { position: absolute; transform: translateX(-50%); top: 3px; }
.axis span:last-child { transform: translateX(-75%); }
summary {
  font-size: 13px;
  font-weight: 600;
  color: rgb(var(--v-theme-primary));
  cursor: pointer;
  padding-block: 8px 2px;
}
.daily-data { max-height: 220px; overflow: auto; }
table { border-collapse: collapse; width: 100%; font-size: 13px; font-variant-numeric: tabular-nums; }
th, td { padding: 5px 8px; border-bottom: 1px solid rgb(var(--v-theme-border)); }
thead th { position: sticky; top: 0; background: rgb(var(--v-theme-primary-light)); }
tbody th { font-weight: 400; }
th:first-child { text-align: left; }
tr > :last-child { text-align: right; }
</style>
