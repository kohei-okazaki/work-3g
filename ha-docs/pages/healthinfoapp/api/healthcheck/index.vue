<template>
  <AppDocs :flow="flow" />
</template>

<script>
import AppDocs from "~/components/AppDocs.vue";

export default {
  components: {
    AppDocs,
  },
  data: function () {
    return {
      flow: [
        {
          id: "1",
          text: "GET /actuator/health/liveness 受付",
          edgeType: "round",
          next: ["2"],
        },
        {
          id: "2",
          text: "ActuatorでAPIサーバーの稼働状態を判定",
          edgeType: "round",
          next: ["3"],
        },
        {
          id: "3",
          text: "正常時はHTTP 200とstatus: UPを返却",
          edgeType: "round",
        },
      ],
    };
  },
};
</script>
