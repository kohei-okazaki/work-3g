<template>
  <div>
    <AppTitle icon="mdi-account" title="一般利用者情報一覧" />
    <AppMessageError v-if="error.hasError" :data="error" />
    <v-row>
      <v-col>
        <v-dialog v-model="dashboardUserEditModal.dialog" max-width="600px">
          <!-- ダイアログ本体 -->
          <v-card>
            <v-card-title>一般利用者情報更新</v-card-title>
            <v-divider></v-divider>
            <br />
            <v-card-text>
              <v-row>
                <v-col class="text-center" cols="12" sm="12">
                  <v-form ref="editDashboardUserForm">
                    <v-text-field
                      v-model="dashboardUserEditModal.mailAddress"
                      label="メールアドレス"
                      clearable
                      :rules="[required]"
                    ></v-text-field>
                    <v-text-field
                      v-model="dashboardUserEditModal.passwordExpire"
                      label="パスワード有効期限"
                      hint="年/月/日"
                      persistent-hint
                      @click="
                        dashboardUserEditModal.isDispCalendar =
                          !dashboardUserEditModal.isDispCalendar
                      "
                      clearable
                      :rules="[required]"
                    ></v-text-field>
                    <template v-if="dashboardUserEditModal.isDispCalendar">
                      <AppDatePicker
                        v-model="dashboardUserEditModal.passwordExpire"
                        no-title
                        @update:model-value="
                          dashboardUserEditModal.isDispCalendar =
                            !dashboardUserEditModal.isDispCalendar
                        "
                      >
                      </AppDatePicker>
                    </template>
                  </v-form>
                </v-col>
              </v-row>
            </v-card-text>
            <v-card-actions class="pt-0">
              <v-spacer></v-spacer>
              <v-btn color="primary" @click="editDashboardUser">
                <v-icon>mdi-newspaper-plus</v-icon>&ensp;更新
              </v-btn>
              <v-btn color="accent" @click="reset">
                <v-icon>mdi-alert</v-icon>&ensp;リセット
              </v-btn>
              <v-btn color="grey" @click="dashboardUserEditModal.dialog = false"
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
          :items="dashboardUserList"
          hide-default-footer
        >
          <!-- v-slotの書き方は以下でないとESLintでエラーになる -->
          <template v-slot:[`item.edit_action`]="{ item }">
            <v-btn
              small
              class="mx-1"
              @click="openDashboardUserEditModal(item.seq_user_id)"
              v-if="isEntryShow"
            >
              <v-icon>mdi-pencil</v-icon>
            </v-btn>
          </template>
          <template v-slot:[`item.delete_flag`]="{ item }">
            <v-icon v-if="item.delete_flag == 1" color="green"
              >mdi-check</v-icon
            >
            <v-icon v-else-if="item.delete_flag == 0">mdi-minus</v-icon>
          </template>
          <template v-slot:[`item.header_flag`]="{ item }">
            <v-icon v-if="item.header_flag == 1" color="green"
              >mdi-check</v-icon
            >
            <v-icon v-else-if="item.header_flag == 0">mdi-minus</v-icon>
          </template>
          <template v-slot:[`item.footer_flag`]="{ item }">
            <v-icon v-if="item.footer_flag == 1" color="green"
              >mdi-check</v-icon
            >
            <v-icon v-else-if="item.footer_flag == 0">mdi-minus</v-icon>
          </template>
          <template v-slot:[`item.mask_flag`]="{ item }">
            <v-icon v-if="item.mask_flag == 1" color="green">mdi-check</v-icon>
            <v-icon v-else-if="item.mask_flag == 0">mdi-minus</v-icon>
          </template>
          <template v-slot:[`item.enclosure_char_flag`]="{ item }">
            <v-icon v-if="item.enclosure_char_flag == 1" color="green"
              >mdi-check</v-icon
            >
            <v-icon v-else-if="item.enclosure_char_flag == 0">mdi-minus</v-icon>
          </template>
        </v-data-table>
        <ModalConfirmModal ref="confirm" />
        <ModalProcessFinishModal ref="finish" />
        <AppLoading :loading="loading" />
        <v-pagination
          v-model="paging.page"
          :length="paging.totalPage"
          @update:model-value="pageChange()"
        />
      </v-col>
    </v-row>
  </div>
</template>

<script setup>
definePageMeta({ path: "/account" });
</script>

<script>
const url = "dashboard_user";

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
      dashboardUserList: [],
      headers: [
        {
          value: "edit_action",
          sortable: false,
        },
        {
          title: "ユーザID",
          value: "seq_user_id",
        },
        {
          title: "メールアドレス",
          value: "mail_address",
        },
        {
          title: "削除フラグ",
          value: "delete_flag",
        },
        {
          title: "パスワード有効期限",
          value: "password_expire",
        },
        {
          title: "備考",
          value: "remarks",
        },
        {
          title: "APIキー",
          value: "api_key",
        },
        {
          title: "登録日時",
          value: "reg_date",
        },
        {
          title: "更新日時",
          value: "update_date",
        },
        {
          title: "ヘッダ利用有無",
          value: "header_flag",
        },
        {
          title: "フッタ利用有無",
          value: "footer_flag",
        },
        {
          title: "マスク利用有無",
          value: "mask_flag",
        },
        {
          title: "囲み文字利用有無",
          value: "enclosure_char_flag",
        },
      ],
      paging: {
        // 現在のページ数
        page: 0,
        // 総ページ数
        totalPage: 0,
      },
      dashboardUserEditModal: {
        dialog: false,
        seqUserId: null,
        mailAddress: null,
        passwordExpire: null,
        isDispCalendar: false,
      },
      required: (value) => !!value || "必ず入力してください",
    };
  },
  methods: {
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
     * 指定したページ数の一般利用者情報リストを取得
     * @param page ページ数
     */
    getDashboardUserList: function (page) {
      this.loading = true;
      // 一般利用者情報一覧取得API
      // APIは0~、frontは1~なのでAPIに合わせfrontのページ数に-1
      let reqUrl = url + "?page=" + (page == null ? 0 : page - 1);
      this.$axios.get(reqUrl).then(
        (response) => {
          if (response.data.result == 0) {
            this.dashboardUserList = response.data.user_list;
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
     * 一般利用者情報編集モーダル表示
     * @param seqUserId ユーザID
     */
    openDashboardUserEditModal: function (seqUserId) {
      this.dashboardUserEditModal.dialog = true;
      this.dashboardUserEditModal.seqUserId = seqUserId;
      for (var i = 0; i < this.dashboardUserList.length; i++) {
        let dashboardUser = this.dashboardUserList[i];
        if (dashboardUser.seq_user_id == seqUserId) {
          this.dashboardUserEditModal.mailAddress = dashboardUser.mail_address;
          // カレンダー表示に対応させるため、YYYY-MM-DD形式に変換する
          this.dashboardUserEditModal.passwordExpire =
            dashboardUser.password_expire.replaceAll("/", "-");
          break;
        }
      }
    },
    /**
     * ページ切り替え処理
     */
    pageChange: function () {
      this.getDashboardUserList(this.paging.page);
    },
    /**
     * 一般利用者情報を更新する
     */
    editDashboardUser: async function () {
      if (!(await this.$isValidForm(this.$refs.editDashboardUserForm))) {
        // 入力値エラーの場合
        return;
      }

      this.loading = true;
      // 一般利用者情報編集API
      let reqUrl = url + "/" + this.dashboardUserEditModal.seqUserId;
      let reqBody = {
        mail_address: this.dashboardUserEditModal.mailAddress,
        password_expire: this.dashboardUserEditModal.passwordExpire.replaceAll(
          "-",
          "/",
        ),
      };

      this.$axios.put(reqUrl, reqBody).then(
        (result) => {
          if (result.data.result == 0) {
            // 処理完了モーダルを表示
            let json = JSON.stringify(reqBody, null, "\t");
            this.$refs.finish.open("一般利用者情報 更新処理", json, {
              color: "blue",
              width: 400,
            });

            // 最新の一般利用者情報を取得する
            this.getDashboardUserList();
            this.loading = false;
          }
        },
        (error) => {
          this.error.hasError = true;
          this.error.message = error.message;

          this.loading = false;
          return error;
        },
      );
      this.dashboardUserEditModal.dialog = false;
    },
    /**
     * 編集モーダルの入力情報をクリアする
     */
    reset: function () {
      this.$refs.editDashboardUserForm.reset();
    },
  },
  created: function () {
    this.checkEntryView();
    this.checkRefView();
    if (this.isRefShow) {
      this.getDashboardUserList();
    }
  },
};
</script>

<style scoped></style>
