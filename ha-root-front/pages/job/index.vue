<template>
  <div>
    <AppTitle icon="mdi-bash" title="バッチ実行ログ一覧" />
    <AppMessageError v-if="error.hasError" :data="error" />
    <v-row v-if="isRefShow">
      <v-col>
        <v-data-table
          :headers="headers"
          :items="jobLogList"
          :items-per-page="-1"
          item-value="job_instance_id"
          hide-default-footer
        >
          <!-- v-slotの書き方は以下でないとESLintでエラーになる -->
          <template v-slot:[`item.status`]="{ item }">
            <v-chip
              :color="getStatusColor(item.status)"
              v-if="item.status != null"
            >
              {{ item.status }}
            </v-chip>
          </template>
          <template v-slot:[`item.parameter_list`]="{ item }">
            <div v-for="(parameter, index) in item.parameter_list" :key="index">
              {{ parameter.name }}={{ parameter.value }}
            </div>
          </template>
        </v-data-table>
        <AppLoading :loading="loading" />
        <v-pagination
          :model-value="paging.page"
          :length="paging.totalPage"
          :disabled="loading"
          @update:model-value="getJobLogList"
        />
      </v-col>
    </v-row>
  </div>
</template>

<script>
import axios from "axios";
const url = process.env.api_base_url + "job";

export default {
  data: function () {
    return {
      error: {
        hasError: false,
        message: null,
      },
      loading: false,
      isRefShow: false,
      jobLogList: [],
      headers: [
        {
          title: "ジョブインスタンスID",
          value: "job_instance_id",
        },
        {
          title: "Job名",
          value: "job_name",
        },
        {
          title: "バッチステータス",
          value: "status",
        },
        {
          title: "開始日時",
          value: "start_time",
        },
        {
          title: "終了日時",
          value: "end_time",
        },
        {
          title: "パラメータ",
          value: "parameter_list",
          sortable: false,
        },
      ],
      paging: {
        // 現在のページ数
        page: 1,
        // 総ページ数
        totalPage: 0,
      },
    };
  },
  created: function () {
    this.checkRefView();
    if (this.isRefShow) {
      // 照会権限がある場合、バッチ実行ログ取得
      this.getJobLogList();
    }
  },
  methods: {
    /**
     * ステータスに応じた色を取得する
     * @param status ステータス
     * @returns 色
     */
    getStatusColor: function (status) {
      if (status == "COMPLETED") {
        return "green";
      } else if (status == "FAILED") {
        return "red";
      }
      return "gray";
    },
    /**
     * 照会権限判定処理
     */
    checkRefView: function () {
      let roles = this.$store.state.auth.roles;
      for (var i = 0; i < roles.length; i++) {
        let role = roles[i];
        if (role.value == "01") {
          this.isRefShow = true;
          return;
        }
      }
      this.isRefShow = false;
    },
    /**
     * 指定したページ数のバッチ実行ログリストを取得
     * @param page ページ数
     */
    async getJobLogList(page = 1) {
      this.loading = true;
      this.error.hasError = false;
      try {
        // APIは0始まり。取得できたページだけを一覧とページ番号に反映する。
        const { data } = await axios.get(`${url}?page=${page - 1}`, {
          headers: { Authorization: this.$store.state.auth.token },
        });
        if (data.result !== "0") {
          this.showError(data);
          return;
        }
        this.jobLogList = data.job_list;
        this.paging.page = data.paging.current_page_num + 1;
        this.paging.totalPage = data.paging.total_page;
      } catch (error) {
        this.showError(error.response?.data);
      } finally {
        this.loading = false;
      }
    },
    showError(data) {
      this.error.hasError = true;
      this.error.message =
        data?.errors?.[0]?.message ||
        data?.error?.message ||
        "バッチ実行ログを取得できませんでした";
    },
  },
};
</script>

<style scoped></style>
