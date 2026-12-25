<template>
  <v-card class="monthly-graph">
    <h2>{{ title }}</h2>
    <p>{{ text }}</p>
    <v-sparkline
      v-if="labels != null && labels.length > 1"
      :labels="labels"
      :model-value="values"
      :color="color"
      line-width="2"
      padding="16"
      smooth
    >
      <template #label="{ value }">
        {{ new Date(value).getMonth() + 1 }}/{{ new Date(value).getDate() }}
      </template>
    </v-sparkline>
    <div class="month-controls">
      <v-btn variant="text" prepend-icon="mdi-chevron-left" @click="subMonth">前月</v-btn>
      <b class="date">{{ viewDate }}</b>
      <v-btn variant="text" append-icon="mdi-chevron-right" @click="addMonth">翌月</v-btn>
    </div>
    <v-divider class="my-2" />
    <v-btn variant="text" color="primary" prepend-icon="mdi-refresh" @click="getGraph">
      最新の登録情報を取得
    </v-btn>
  </v-card>
</template>

<script>
export default {
  props: {
    error: Object,
    labels: Array,
    values: Array,
    title: String,
    text: String,
    color: String,
  },
  data: function () {
    return {
      date: new Date(),
      viewDate: "",
    };
  },
  methods: {
    getGraph: function () {
      var y = this.date.getFullYear();
      var m = ("00" + (this.date.getMonth() + 1)).slice(-2);
      this.$emit("get-graph", y + m);
    },
    subMonth: function () {
      this.date.setMonth(this.date.getMonth() - 1);
      var y = this.date.getFullYear();
      var m = ("00" + (this.date.getMonth() + 1)).slice(-2);
      this.viewDate = y + "/" + m;
    },
    addMonth: function () {
      this.date.setMonth(this.date.getMonth() + 1);
      var y = this.date.getFullYear();
      var m = ("00" + (this.date.getMonth() + 1)).slice(-2);
      this.viewDate = y + "/" + m;
    },
  },
  computed: {
    titleDate: function () {
      var y = this.date.getFullYear();
      var m = ("00" + (this.date.getMonth() + 1)).slice(-2);
      return y + "/" + m;
    },
  },
  watch: {
    viewDate: {
      immediate: true,
      handler: function () {
        var y = this.date.getFullYear();
        var m = ("00" + (this.date.getMonth() + 1)).slice(-2);
        this.viewDate = y + "/" + m;
      },
    },
  },
};
</script>

<style scoped>
.monthly-graph {
  height: 100%;
  display: flex;
  flex-direction: column;
  padding: 20px;
  align-items: stretch;
}
h2 { font-size: 17px; margin: 0; }
p {
  font-size: 13px;
  margin: 4px 0 12px;
  color: rgb(var(--v-theme-on-surface-variant));
}
.month-controls {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: auto;
}
@media (max-width: 599px) {
  .monthly-graph { padding: 16px; }
  .month-controls .v-btn { padding-inline: 10px; }
}
</style>
