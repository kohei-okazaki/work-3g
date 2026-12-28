<template>
  <div>
    <AppTitle icon="mdi-account-cog-outline" title="管理者設定" />
    <AppMessageError v-if="error.hasError" :data="error" />
    <AppMessageSuccess v-if="apiResult.isSuccess" :data="apiResult" />
    <v-card>
      <v-form ref="editForm" @submit.prevent="openUserEditModal">
        <section>
          <h2>基本情報</h2>
          <div>
            <div class="fields">
              <v-text-field
                :model-value="editUserForm.seqLoginId"
                label="ログインID"
                autocomplete="username"
                prepend-inner-icon="mdi-account-outline"
                readonly
              />
              <div @keydown.esc="isDispCalendar = false">
                <v-text-field
                  v-model="editUserForm.passwordExpire"
                  label="パスワード有効期限"
                  placeholder="YYYY-MM-DD"
                  :rules="[required]"
                  clearable
                  @click="isDispCalendar = !isDispCalendar"
                >
                  <template #append-inner>
                    <v-btn
                      type="button"
                      variant="text"
                      icon="mdi-calendar-month-outline"
                      size="small"
                      aria-label="有効期限のカレンダー"
                      :aria-expanded="isDispCalendar"
                      @click.stop="isDispCalendar = !isDispCalendar"
                    />
                  </template>
                </v-text-field>
                <div v-if="isDispCalendar" class="overflow-auto">
                  <AppDatePicker
                    v-model="editUserForm.passwordExpire"
                    @update:model-value="isDispCalendar = false"
                  />
                </div>
              </div>
            </div>
            <v-textarea
              v-model="editUserForm.remarks"
              label="備考"
              rows="2"
              hide-details="auto"
              clearable
            />
          </div>
        </section>
        <section>
          <h2>パスワード変更</h2>
          <div>
            <p class="mb-4">変更する場合のみ、現在のパスワードと15〜72文字の新しいパスワードを入力してください。</p>
            <div class="fields">
              <AppPasswordField
                v-model="editUserForm.currentPassword"
                label="現在のパスワード"
                autocomplete="current-password"
                :rules="editUserForm.password ? [required, passwordLength] : []"
                hide-details="auto"
                clearable
              />
              <AppPasswordField
                v-model="editUserForm.password"
                label="更新後パスワード"
                autocomplete="new-password"
                :rules="[newPassword]"
                hide-details="auto"
                clearable
              />
            </div>
          </div>
        </section>
        <section aria-labelledby="role-title">
          <h2 id="role-title">権限</h2>
          <div>
            <p v-if="!canEditRoles">権限を変更できるのは管理者権限を持つ場合のみです。</p>
            <p v-else>権限を1つ以上選択してください。</p>
            <div class="d-flex flex-wrap ga-4">
              <v-checkbox
                v-for="role in roles"
                :key="role.value"
                v-model="userRoles"
                class="flex-grow-0"
                :disabled="!canEditRoles"
                :label="role.label"
                :value="role.value"
                :rules="[required]"
                hide-details
              />
            </div>
          </div>
        </section>
        <section class="align-center">
          <h2>削除設定</h2>
          <v-switch
            v-model="editUserForm.deleteFlag"
            label="この管理者を削除する"
            color="error"
            hide-details
          />
        </section>
        <div class="actions d-flex justify-end">
          <v-btn color="primary" type="submit" prepend-icon="mdi-check" :disabled="loading">更新</v-btn>
        </div>
      </v-form>
    </v-card>
    <ModalConfirmModal ref="confirm" />
    <AppLoading :loading="loading" />
    <UserRetrieve
      :seqLoginId="editUserForm.seqLoginId"
      @setRetrieveApiResult="setRetrieveApiResult"
    />
    <UserDataSave ref="userDataSave" />
  </div>
</template>

<script>
import { newPassword, passwordLength } from "../../../utils/password.mjs";

const url = "user/";
const rolesUrl = "roles";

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
  computed: {
    canEditRoles() {
      return this.$store.state.auth.roles.some((role) => role.value === "00");
    },
  },
  methods: {
    newPassword,
    passwordLength,
    /**
     * ユーザ更新確認モーダル表示
     */
    async openUserEditModal(event) {
      let validateResult = this.validate();
      if (validateResult != null) {
        // 妥当性チェックエラーの場合
        this.error.hasError = true;
        this.error.message = validateResult.message;
        return;
      }
      if (this.loading || !(await event).valid) {
        return;
      }
      if (
        await this.$refs.confirm.open("ユーザ更新", "管理者設定を更新しますか？", {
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
        const result = await this.$axios.put(reqUrl, reqBody);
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
        const result = await this.$axios.get(rolesUrl);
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

<style scoped>
section,
.actions {
  padding: 20px 24px;
}

section {
  display: grid;
  grid-template-columns: 160px minmax(0, 1fr);
  gap: 16px;
  border-bottom: 1px solid rgb(var(--v-theme-border));
}

h2 {
  margin: 0;
  font-size: 15px;
}

p {
  margin: 0;
  color: rgb(var(--v-theme-on-surface-variant));
  font-size: 13px;
}

.fields {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
}

@media (max-width: 839px) {
  section,
  .actions {
    padding: 16px;
  }

  section {
    grid-template-columns: minmax(0, 1fr);
  }
}

@media (max-width: 599px) {
  .fields {
    grid-template-columns: minmax(0, 1fr);
  }

  .actions > .v-btn {
    width: 100%;
  }
}
</style>
