<template>
  <div>
    <AppList
      :list="list"
      title="一般利用者情報一覧"
      icon="mdi-account-multiple-outline"
      :headers="headers"
      :fields="fields"
      item-key="seq_user_id"
      detail-title="一般利用者情報"
      detail-label="一般利用者の詳細を表示"
      :busy="editor.busy"
    >
      <template #[`item.mail_address`]="{ item, open }">
        <button type="button" class="list-link list-truncate" @click="open(item)">
          {{ item.mail_address || "未設定" }}
        </button>
      </template>
      <template #[`item.edit_action`]="{ item }">
        <v-btn
          v-if="list.canWrite"
          icon="mdi-pencil"
          color="primary"
          variant="text"
          size="small"
          aria-label="一般利用者を編集"
          :disabled="editor.busy || list.loading || list.stale"
          @click="editor.open(item)"
        />
      </template>
      <template v-for="flag in flags" :key="flag.key" #[`item.${flag.key}`]="{ item }">
        <v-icon
          :icon="item[flag.key] === '1' ? 'mdi-check' : 'mdi-minus'"
          :color="item[flag.key] === '1' ? 'success' : undefined"
          :aria-label="flagText(item[flag.key])"
          role="img"
        />
      </template>
      <template #[`item.remarks`]="{ item }">
        <span class="list-truncate">{{ item.remarks || "—" }}</span>
      </template>
      <template #detail="{ item }">
        <dl class="detail-fields">
          <dt>利用者ID</dt><dd>{{ item.seq_user_id }}</dd>
          <dt>メールアドレス</dt><dd>{{ item.mail_address || "未設定" }}</dd>
          <dt>パスワード有効期限</dt><dd>{{ item.password_expire || "—" }}</dd>
          <dt>削除フラグ</dt><dd>{{ flagText(item.delete_flag) }}</dd>
          <dt>備考</dt><dd>{{ item.remarks || "—" }}</dd>
          <dt>登録日時</dt><dd>{{ item.reg_date || "—" }}</dd>
          <dt>更新日時</dt><dd>{{ item.update_date || "—" }}</dd>
        </dl>
        <h3 class="text-subtitle-1 font-weight-bold mt-6">ファイル設定</h3>
        <dl class="detail-fields">
          <template v-for="flag in fileFlags" :key="flag.key">
            <dt>{{ flag.title }}</dt><dd>{{ flagText(item[flag.key]) }}</dd>
          </template>
        </dl>
      </template>
    </AppList>
    <AppEditDialog
      :can-save="list.canWrite && list.canRead"
      v-if="list.canRead && list.canWrite"
      v-model="editor.show"
      title="一般利用者情報更新"
      :dirty="editor.dirty"
      :busy="editor.busy"
      :error="editor.error"
      submit-label="更新"
      @submit="editor.save"
      @reset="editor.reset"
    >
      <v-text-field
        v-model="editor.draft.mail_address"
        label="メールアドレス"
        aria-label="メールアドレス"
        inputmode="email"
        autocomplete="off"
        clearable
        required
        :rules="[required]"
      />
      <AppDateField
        v-model="editor.draft.password_expire"
        label="パスワード有効期限"
        required
        :rules="[required]"
      />
    </AppEditDialog>
  </div>
</template>

<script setup>
import { computed } from "vue";
import { usePagedList } from "~/composables/usePagedList.js";
import { useRowEdit } from "~/composables/useRowEdit.js";

definePageMeta({ path: "/account" });

const list = usePagedList("dashboard_user", "user_list", "一般利用者情報を取得できませんでした");
const fields = [
  { key: "seq_user_id", label: "利用者ID" },
  { key: "mail_address", label: "メールアドレス" },
];
const fileFlags = [
  { title: "ヘッダ", key: "header_flag" },
  { title: "フッタ", key: "footer_flag" },
  { title: "マスク", key: "mask_flag" },
  { title: "囲み文字", key: "enclosure_char_flag" },
];
const flags = [...fileFlags, { title: "削除フラグ", key: "delete_flag" }];
const headers = computed(() => [
  { title: "利用者ID", key: "seq_user_id" },
  { title: "メールアドレス", key: "mail_address" },
  ...(list.canWrite ? [{ title: "編集", key: "edit_action", sortable: false }] : []),
  { title: "パスワード有効期限", key: "password_expire", secondary: true },
  ...flags.map(flag => ({ ...flag, align: "center", secondary: true })),
  { title: "備考", key: "remarks", secondary: true },
  { title: "登録日時", key: "reg_date", secondary: true },
  { title: "更新日時", key: "update_date", secondary: true },
]);

function flagText(value) {
  return value === "1" ? "あり" : value === "0" ? "なし" : "—";
}

const required = value => !!value?.trim() || "必ず入力してください";
const editor = useRowEdit(list, {
  resource: "dashboard_user",
  itemKey: "seq_user_id",
  name: "一般利用者情報",
  toDraft: item => ({
    mail_address: item.mail_address ?? "",
    password_expire: item.password_expire?.replaceAll("/", "-") ?? "",
  }),
  toPayload: draft => ({
    mail_address: draft.mail_address,
    password_expire: draft.password_expire.replaceAll("-", "/"),
  }),
});
</script>
