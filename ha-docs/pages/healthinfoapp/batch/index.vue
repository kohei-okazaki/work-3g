<template>
  <AppTimeChart :timelines="timelines" />
</template>

<script>
import AppTimeChart from "~/components/AppTimeChart.vue";

export default {
  components: {
    AppTimeChart,
  },
  data: function () {
    return {
      timelines: [
        {
          name: "ヘルスチェックバッチ",
          date: "毎日 毎時:00:00",
        },
        {
          name: "月次健康情報集計バッチ",
          date: "毎月 1日 00:00:00",
        },
        {
          name: "健康情報一括登録バッチ",
          date: "毎日 10:00:00",
        },
        {
          name: "健康情報連携バッチ",
          date: "毎日 22:00:00",
        },
      ],
    };
  },
};
</script>
