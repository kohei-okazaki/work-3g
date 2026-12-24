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
          id: "start",
          text: "GET /actuator/health/liveness 受付",
          edgeType: "round",
          next: ["response"],
        },
        {
          id: "response",
          text: "ActuatorでAPIサーバーの稼働状態を判定",
          edgeType: "round",
          next: ["success"],
        },
        {
          id: "success",
          text: "正常時はHTTP 200とstatus: UPを返却",
          edgeType: "round",
        },
      ],
    };
  },
};
</script>
