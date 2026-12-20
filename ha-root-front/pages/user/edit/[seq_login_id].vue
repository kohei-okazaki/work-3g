<template>
  <div>
    <AppTitle icon="mdi-account-edit" title="ユーザ編集" />
    <AppMessageError v-if="error.hasError" :data="error" />
    <AppMessageSuccess v-if="apiResult.isSuccess" :data="apiResult" />
    <v-row justify="center" align="center">
      <v-col class="text-center" cols="12" sm="8" md="8">
        <v-card>
          <v-form ref="editForm">
            <v-card-text>
              <v-text-field
                v-model="editUserForm.seqLoginId"
                label="更新対象の管理者ユーザのログインID"
                disabled
                >{{ editUserForm.seqLoginId }}</v-text-field
              >
            </v-card-text>
            <v-card-title>削除フラグ</v-card-title>
            <v-card-text>
              <v-switch
                :label="!editUserForm.deleteFlag ? '削除しない' : '削除する'"
                v-model="editUserForm.deleteFlag"
              ></v-switch>
            </v-card-text>

            <v-card-title>パスワード</v-card-title>
            <v-card-text>
              <v-text-field
                v-model="editUserForm.currentPassword"
                label="現在のパスワード"
                type="password"
                autocomplete="current-password"
                :rules="editUserForm.password ? [required, passwordLength] : []"
                clearable
              />
              <v-text-field
                v-model="editUserForm.password"
                label="更新後パスワード"
                type="password"
                autocomplete="new-password"
                hint="変更する場合は現在のパスワードと、15〜72文字の新しいパスワードを入力してください"
                persistent-hint
                :rules="[newPassword]"
                clearable
              />
            </v-card-text>

            <v-card-title>パスワード有効期限</v-card-title>
            <v-card-text>
              <v-text-field
                v-model="editUserForm.passwordExpire"
                label="日付"
                hint="年/月/日"
                persistent-hint
                @click="isDispCalendar = !isDispCalendar"
                clearable
                :rules="[required]"
              ></v-text-field>
              <template v-if="isDispCalendar">
                <AppDatePicker
                  v-model="editUserForm.passwordExpire"
                  no-title
                  @update:model-value="isDispCalendar = !isDispCalendar"
                ></AppDatePicker>
              </template>
            </v-card-text>

            <v-card-title>備考</v-card-title>
            <v-card-text>
              <v-textarea
                v-model="editUserForm.remarks"
                label="備考"
                clearable
                >{{ editUserForm.remarks }}</v-textarea
              >
            </v-card-text>

            <v-card-title>権限</v-card-title>
            <v-card-text>
              <v-checkbox
                v-model="userRoles"
                v-for="(role, i) in roles"
                :key="i"
                :label="role.label"
                :value="role.value"
                :rules="[required]"
                hide-details
              ></v-checkbox>
              <br />
              <v-divider />
            </v-card-text>
            <v-card-actions>
              <v-btn color="primary" @click="openUserEditModal">
                <v-icon>mdi-comment-edit</v-icon>&ensp;更新
              </v-btn>
            </v-card-actions>
          </v-form>
        </v-card>
        <ModalConfirmModal ref="confirm" />
        <AppLoading :loading="loading" />
        <UserRetrieve
          :seqLoginId="editUserForm.seqLoginId"
          @setRetrieveApiResult="setRetrieveApiResult"
        />
        <UserDataSave ref="userDataSave" />
      </v-col>
    </v-row>
  </div>
</template>

<script>
import axios from "axios";
import { newPassword, passwordLength } from "../../../utils/password.mjs";

let url = process.env.api_base_url + "user/";
let rolesUrl = process.env.api_base_url + "roles";

function getErrorMessage(data, fallback) {
  const messages = Array.isArray(data?.errors)
    ? data.errors.map((error) => error?.message).filter(Boolean).join("\n")
    : "";
  return messages || data?.error?.message || fallback;
}

export default {
  data: function () {
    return {
      loading: false,
      error: {
        hasError: false,
        message: null,
      },
      apiResult: {
        isSuccess: false,
        message: "",
      },
      required: (value) => !!value || "必ず入力してください",
      isDispCalendar: false,
      editUserForm: {
        seqLoginId: null,
        deleteFlag: false,
        currentPassword: null,
        password: null,
        passwordExpire: null,
        remarks: null,
      },
      // editUserFormの中で定義すると#setRetrieveApiResultの影響のようで権限を一気に2つ以上消せない状態になる
      userRoles: [],
      roles: [],
    };
  },
  methods: {
    newPassword,
    passwordLength,
    /**
     * ユーザ更新確認モーダル表示
     */
    async openUserEditModal() {
      let validateResult = this.validate();
      if (validateResult != null) {
        // 妥当性チェックエラーの場合
        this.error.hasError = true;
        this.error.message = validateResult.message;
        return;
      }
      if (!(await this.$isValidForm(this.$refs.editForm))) {
        return;
      }
      if (
        await this.$refs.confirm.open("ユーザ更新", "", {
          color: "blue",
          width: 400,
        })
      ) {
        if (await this.$isValidForm(this.$refs.editForm)) {
          this.updateUser();
        }
      }
    },
    /**
     * 妥当性チェック
     */
    validate: function () {
      if (this.userRoles == null || this.userRoles.length == 0) {
        // 権限配列がnullまたは未指定の場合、エラー
        return {
          message: "権限が未指定です",
        };
      }
      return null;
    },
    /**
     * ユーザ更新処理
     */
    updateUser: async function () {
      this.loading = true;
      this.error.hasError = false;
      this.error.message = null;
      this.apiResult.isSuccess = false;
      this.apiResult.message = "";
      try {
        let headers = {
          Authorization: this.$store.state.auth.token,
        };
        // ユーザ情報編集API
        let reqUrl = url + this.editUserForm.seqLoginId;
        let reqBody = {
          roles: this.userRoles,
          delete_flag: this.editUserForm.deleteFlag,
          remarks: this.editUserForm.remarks,
          password: this.editUserForm.password,
          current_password: this.editUserForm.password ? this.editUserForm.currentPassword : undefined,
          password_expire: this.editUserForm.passwordExpire.replaceAll("-", "/"),
        };
        const result = await axios.put(reqUrl, reqBody, { headers });
        if (result?.data?.result == "0") {
          this.apiResult.isSuccess = true;
          this.apiResult.message = "更新完了";
          this.saveUpdateData();
        } else {
          this.error.hasError = true;
          this.error.message = getErrorMessage(
            result?.data,
            "ユーザ情報の更新に失敗しました。",
          );
        }
      } catch (error) {
        this.error.hasError = true;
        this.error.message = getErrorMessage(
          error?.response?.data,
          error?.message || "ユーザ情報の更新に失敗しました。",
        );
      } finally {
        this.editUserForm.password = null;
        this.editUserForm.currentPassword = null;
        this.loading = false;
      }
    },
    /**
     * 権限リスト取得
     */
    getRoles: async function () {
      this.loading = true;
      this.error.hasError = false;
      this.error.message = null;
      try {
        let headers = {
          Authorization: this.$store.state.auth.token,
        };
        const result = await axios.get(rolesUrl, { headers });
        if (result?.data?.result === "0") {
          this.roles = result.data.roles;
        } else {
          this.error.hasError = true;
          this.error.message = getErrorMessage(
            result?.data,
            "権限一覧の取得に失敗しました。",
          );
        }
      } catch (error) {
        this.error.hasError = true;
        this.error.message = getErrorMessage(
          error?.response?.data,
          error?.message || "権限一覧の取得に失敗しました。",
        );
        console.log("roles [error]=" + error);
      } finally {
        this.loading = false;
      }
    },
    /**
     * ユーザ更新後、storeのユーザ情報を更新
     */
    saveUpdateData: function () {
      this.$refs.userDataSave.save(this.editUserForm.seqLoginId);
    },
    /**
     * ユーザ情報取得コンポーネントからのイベント
     * @param retrieveApiResult
     */
    setRetrieveApiResult: function (retrieveApiResult) {
      this.editUserForm = retrieveApiResult;
    },
  },
  created: function () {
    // ログインID
    this.editUserForm.seqLoginId = this.$store.state.auth.seq_login_id;
  },
  mounted: function () {
    // 権限リスト
    this.getRoles();
    // ユーザ権限
    this.userRoles = this.$store.state.auth.roles.map((item) => item.value);
  },
};
</script>

<style scoped></style>
