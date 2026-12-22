<template>
  <div>
    <AppMessageError v-if="error.hasError" :data="error" />
    <br />
    <v-alert type="info" border="start" elevation="2" v-if="canRead && hasInquiryNotice">
      <nuxt-link to="/inquiry" class="inquiry-link"
        >問い合わせ通知があります</nuxt-link
      >
    </v-alert>
    <br />
    <v-alert v-if="!canRead" type="info">照会権限がありません。</v-alert>
    <v-row v-else justify="center" align="center">
      <v-col cols="6" xs="12" sm="12" md="6">
        <TopMonthlyGraph
          :error="error"
          :labels="dashboardUserLabels"
          :values="dashboardUserValues"
          title="ユーザ登録者数"
          text="下記年月に登録した全ユーザ数"
          color="teal"
          @get-graph="getDashboardUserGraph"
        />
      </v-col>
      <v-col cols="6" xs="12" sm="12" md="6">
        <TopMonthlyGraph
          :error="error"
          :labels="healthInfoLabels"
          :values="healthInfoValues"
          title="健康情報登録数"
          text="下記年月に登録した全ユーザの健康情報登録数"
          color="cyan"
          @get-graph="getHealthInfoGraph"
        />
      </v-col>
    </v-row>
  </div>
</template>

<script>
const url = "top";
const inquiryNoticeUrl = "inquiry/notice";

export default {
  data: function () {
    return {
      error: {
        hasError: false,
        message: null,
      },
      healthInfoLabels: [],
      healthInfoValues: [],
      dashboardUserLabels: [],
      dashboardUserValues: [],
      // 問い合わせ通知(デフォルト : False)
      hasInquiryNotice: false,
    };
  },
  computed: {
    canRead() {
      return this.$store.state.auth.roles.some((role) => role.value === "01");
    },
  },
  methods: {
    /**
     * グラフを取得する
     * @param d 日付(YYYYMM)
     */
    getGraph: function (d) {
      let param = d == null ? "" : "?date=" + d;
      // Top情報取得API
      this.$axios.get(url + param).then(
        (response) => {
          if (response.data.result == 0) {
            this.healthInfoLabels =
              response.data.health_info_reg_graph_list.map((item) => item.date);
            this.healthInfoValues =
              response.data.health_info_reg_graph_list.map(
                (item) => item.count,
              );
            this.dashboardUserLabels = response.data.user_reg_graph_list.map(
              (item) => item.date,
            );
            this.dashboardUserValues = response.data.user_reg_graph_list.map(
              (item) => item.count,
            );
          } else {
            this.error.hasError = true;
            this.error.message = response.data.error.message;
          }
        },
        (error) => {
          this.error.hasError = true;
          this.error.message = error.message;

          return error;
        },
      );
    },
    /**
     * 健康情報グラフを取得する
     * @param d 日付(YYYYMM)
     */
    getHealthInfoGraph: function (d) {
      let param = d == null ? "" : "?date=" + d;
      // Top情報(健康情報)取得API
      this.$axios.get(url + "/healthinfo" + param).then(
        (response) => {
          if (response.data.result == 0) {
            this.healthInfoLabels =
              response.data.health_info_reg_graph_list.map((item) => item.date);
            this.healthInfoValues =
              response.data.health_info_reg_graph_list.map(
                (item) => item.count,
              );
          } else {
            this.error.hasError = true;
            this.error.message = response.data.error.message;
          }
        },
        (error) => {
          this.error.hasError = true;
          this.error.message = error.message;

          return error;
        },
      );
    },
    /**
     * 一般利用者グラフを取得する
     * @param d 日付(YYYYMM)
     */
    getDashboardUserGraph: function (d) {
      let param = d == null ? "" : "?date=" + d;
      // Top情報(一般利用者情報)取得API
      this.$axios.get(url + "/dashboard_user" + param).then(
        (response) => {
          if (response.data.result == 0) {
            this.dashboardUserLabels = response.data.user_reg_graph_list.map(
              (item) => item.date,
            );
            this.dashboardUserValues = response.data.user_reg_graph_list.map(
              (item) => item.count,
            );
          } else {
            this.error.hasError = true;
            this.error.message = response.data.error.message;
          }
        },
        (error) => {
          this.error.hasError = true;
          this.error.message = error.message;

          return error;
        },
      );
    },
    /**
     * 問い合わせ通知を取得する
     */
    getInquiryNotice: function () {
      this.$axios.get(inquiryNoticeUrl).then(
        (response) => {
          if (response.data.result == 0) {
            this.hasInquiryNotice = response.data.count > 0;
          } else {
            this.error.hasError = true;
            this.error.message = response.data.error.message;
          }
        },
        (error) => {
          this.error.hasError = true;
          this.error.message = error.message;

          return error;
        },
      );
    },
  },
  mounted: function () {
    if (!this.canRead) return;
    this.getGraph();
    this.getInquiryNotice();
  },
};
</script>

<style scoped>
.inquiry-link {
  color: inherit;
  text-decoration: underline;
  display: block;
}
.inquiry-alert {
  background-color: #e0f7fa !important;
}
</style>
