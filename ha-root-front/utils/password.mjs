// HTML の maxlength による切り詰めを避け、サーバーと同じくコードポイントで数える。
export function passwordLength(value) {
  return !value || Array.from(value).length <= 72
    || "パスワードは72文字以内にしてください";
}

// 空欄の可否は画面側で指定する。既存パスワードには最小長を課さない。
export function newPassword(value) {
  return !value || (Array.from(value).length >= 15 && passwordLength(value))
    || "パスワードは15〜72文字で入力してください";
}
