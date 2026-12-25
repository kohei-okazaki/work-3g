import { expect } from "@playwright/test";

export async function editDashboardUser(page) {
  const row = page.getByRole("row", { name: /before@example\.invalid/ });
  await expect(row).toBeVisible();
  await row.getByRole("button", { name: "一般利用者を編集" }).click();
  const edit = page.getByRole("dialog").filter({ hasText: "一般利用者情報更新" });
  const mail = edit.getByRole("textbox", { name: "メールアドレス", exact: true });
  await expect(mail).toHaveValue("before@example.invalid");
  await expect(edit.getByLabel("パスワード有効期限", { exact: true })).toHaveValue("2028-01-02");
  await mail.fill("after@example.invalid");
  await edit.getByRole("button", { name: "更新", exact: true }).click();

  const finished = page.getByRole("status").filter({ hasText: "一般利用者情報を更新しました。" });
  await expect(finished).toBeVisible();
  await expect(edit).toBeHidden();
  await expect(page.getByRole("row", { name: /after@example\.invalid/ })).toBeVisible();
  await expect(row).toHaveCount(0);
}
