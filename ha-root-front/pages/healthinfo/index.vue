<template>
  <div>
    <AppTitle icon="mdi-heart-pulse" title="健康情報一覧" />
    <AppMessageError v-if="error.hasError" :data="error" />
    <v-row>
      <v-col>
        <v-dialog v-model="healthInfoEditModal.dialog" max-width="600px">
          <!-- ダイアログ本体 -->
          <v-card>
            <v-card-title>健康情報更新</v-card-title>
            <v-divider></v-divider>
            <v-card-text>
              <v-row>
                <v-col class="text-center" cols="12" sm="12">
                  <v-form ref="editHealthInfoForm">
                    <v-text-field
                      v-model="healthInfoEditModal.height"
                      label="身長"
                      clearable
                      :rules="[required]"
                    ></v-text-field>
                    <v-text-field
                      v-model="healthInfoEditModal.weight"
                      label="体重"
                      clearable
                      :rules="[required]"
                    ></v-text-field>
                    <v-text-field
                      v-for="field in measurements"
                      :key="field.key"
                      v-model="healthInfoEditModal[field.key]"
                      :label="field.title"
                      inputmode="decimal"
                      clearable
                      :rules="[(value) => validMeasurement(field.key, value)]"
                    />
                  </v-form>
                </v-col>
              </v-row>
            </v-card-text>
            <v-card-actions class="pt-0">
              <v-spacer></v-spacer>
              <v-btn color="primary" @click="editHealthInfo">
                <v-icon>mdi-newspaper-plus</v-icon>&ensp;更新
              </v-btn>
              <v-btn color="accent" @click="reset">
                <v-icon>mdi-alert</v-icon>&ensp;リセット
              </v-btn>
              <v-btn color="grey" @click="healthInfoEditModal.dialog = false"
                >取消</v-btn
              >
            </v-card-actions>
          </v-card>
        </v-dialog>
      </v-col>
    </v-row>
    <v-row v-if="isRefShow">
      <v-col>
        <v-data-table
          :headers="headers"
          :items="healthInfoList"
          hide-default-footer
        >
          <template v-slot:[`item.edit_action`]="{ item }">
            <v-btn
              small
              class="mx-1"
              aria-label="健康情報を編集"
              @click="openHealthInfoEditModal(item.seq_health_info_id)"
              v-if="isEntryShow"
            >
              <v-icon>mdi-pencil</v-icon>
            </v-btn>
          </template>
        </v-data-table>
        <v-pagination
          v-model="paging.page"
          :length="paging.totalPage"
          @update:model-value="pageChange()"
        />
        <AppLoading :loading="loading" />
      </v-col>
    </v-row>
  </div>
</template>

<script>
const url = "healthinfo";

const measurements = [
  { title: "体脂肪率 (%)", key: "body_fat_percentage" },
  { title: "筋肉量 (kg)", key: "muscle_mass" },
  { title: "腹囲 (cm)", key: "waist_circumference" },
];

export default {
  data: function () {
    return {
      error: {
        hasError: false,
        message: null,
      },
      loading: false,
      isRefShow: false,
      isEntryShow: false,
      healthInfoList: [],
      measurements,
      headers: [
        {
          value: "edit_action",
          sortable: false,
        },
        {
          title: "健康情報ID",
          value: "seq_health_info_id",
        },
        {
          title: "ユーザID",
          value: "seq_user_id",
        },
        {
          title: "身長(cm)",
          value: "height",
        },
        {
          title: "体重(kg)",
          value: "weight",
        },
        {
          title: "BMI",
          value: "bmi",
        },
        {
          title: "標準体重(kg)",
          value: "standard_weight",
        },
        ...measurements.map(({ title, key }) => ({ title, value: key })),
        { title: "体脂肪量 (kg)", value: "body_fat_mass" },
        { title: "除脂肪体重 (kg)", value: "lean_body_mass" },
        {
          title: "肥満度",
          value: "bmi_status.message",
        },
        {
          title: "健康情報登録日時",
          value: "health_info_reg_date",
        },
      ],
      paging: {
        // 現在のページ数
        page: 0,
        // 総ページ数
        totalPage: 0,
      },
      healthInfoEditModal: {
        dialog: false,
        seqHealthInfoId: null,
        seqUserId: null,
        height: null,
        weight: null,
      },
      required: (value) => !!value || "必ず入力してください",
    };
  },
  created: function () {
    this.checkEntryView();
    this.checkRefView();
    if (this.isRefShow) {
      this.getHealthInfoList();
    }
  },
  methods: {
    validMeasurement(key, value) {
      if (value == null || value === "") return true;
      if (!/^[0-9]{1,3}([.][0-9]{1,3})?$/.test(value) || Number(value) <= 0) {
        return "正の数を整数3桁、小数3桁以内で入力してください";
      }
      if (key === "body_fat_percentage" && Number(value) >= 100) return "100未満で入力してください";
      if (key === "muscle_mass" && Number(value) > Number(this.healthInfoEditModal.weight)) {
        return "体重以下で入力してください";
      }
      return true;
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
     * 登録権限判定処理
     */
    checkEntryView: function () {
      let roles = this.$store.state.auth.roles;
      for (var i = 0; i < roles.length; i++) {
        let role = roles[i];
        if (role.value == "02") {
          this.isEntryShow = true;
          return;
        }
      }
      this.isEntryShow = false;
    },
    /**
     * 健康情報取得処理
     * @param page ページ数
     */
    getHealthInfoList: function (page) {
      this.loading = true;
      // 健康情報一覧取得API
      // APIは0~、frontは1~なのでAPIに合わせfrontのページ数に-1
      let reqUrl = url + "?page=" + (page == null ? 0 : page - 1);
      this.$axios.get(reqUrl).then(
        (response) => {
          if (response.data.result == 0) {
            this.healthInfoList = response.data.health_info_list;
            // APIは0~、frontは1~なのでfrontに合わせAPIの戻り値に+1
            this.paging.page = response.data.paging.current_page_num + 1;
            this.paging.totalPage = response.data.paging.total_page;
          } else {
            this.error.hasError = true;
            this.error.message = response.data.error.message;
          }
          this.loading = false;
        },
        (error) => {
          this.error.hasError = true;
          this.error.message = error.message;
          this.loading = false;

          return error;
        },
      );
    },
    /**
     * 健康情報編集モーダルを開く
     * @param seqHealthInfoId 健康情報ID
     */
    openHealthInfoEditModal: function (seqHealthInfoId) {
      this.healthInfoEditModal.dialog = true;
      this.healthInfoEditModal.seqHealthInfoId = seqHealthInfoId;
      let tempHealthInfo = this.healthInfoList.find(
        (o) => o.seq_health_info_id === seqHealthInfoId,
      );
      this.healthInfoEditModal.seqUserId = tempHealthInfo?.seq_user_id;
      this.healthInfoEditModal.height = tempHealthInfo?.height;
      this.healthInfoEditModal.weight = tempHealthInfo?.weight;
      for (const { key } of measurements) {
        this.healthInfoEditModal[key] = tempHealthInfo?.[key] ?? null;
      }
    },
    /**
     * ページ切り替え処理
     */
    pageChange: function () {
      this.getHealthInfoList(this.paging.page);
    },
    /**
     * 健康情報編集処理を行う
     */
    editHealthInfo: async function () {
      if (!(await this.$isValidForm(this.$refs.editHealthInfoForm))) {
        // 入力値エラーの場合
        return;
      }
      this.loading = true;
      // 健康情報編集API
      let reqUrl = url + "/" + this.healthInfoEditModal.seqHealthInfoId;
      let reqBody = {
        seq_user_id: this.healthInfoEditModal.seqUserId,
        height: this.healthInfoEditModal.height,
        weight: this.healthInfoEditModal.weight,
        ...Object.fromEntries(measurements.map(({ key }) => {
          const value = this.healthInfoEditModal[key];
          return [key, value == null || value === "" ? null : Number(value)];
        })),
      };

      this.$axios.put(reqUrl, reqBody).then(
        (result) => {
          if (result.data.result != "0") {
            this.error.hasError = true;
            this.error.message = result.data.error.message;
          }
          this.loading = false;

          // 最新の健康情報取得
          this.getHealthInfoList();
        },
        (error) => {
          this.error.hasError = true;
          this.error.message = error.message;

          return error;
        },
      );
      this.healthInfoEditModal.dialog = false;
    },
    /**
     * 編集モーダルの入力情報をクリアする
     */
    reset: function () {
      this.$refs.editHealthInfoForm.reset();
    },
  },
};
</script>

<style scoped></style>
