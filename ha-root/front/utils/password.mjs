const utf8 = new TextEncoder();

// 必須判定は各画面に委ね、保存・照合する値を切り詰めずに検証する。
export function passwordLength(value) {
  return !value || utf8.encode(value).byteLength <= 72
    || "パスワードはUTF-8で72バイト以内にしてください";
}
