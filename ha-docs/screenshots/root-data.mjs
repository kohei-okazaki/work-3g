import { listResponses } from "../../ha-root-front/tests/e2e/listResponses.mjs";

const roles = [{ label: "管理者", value: "00" }, { label: "照会", value: "01" }, { label: "変更", value: "02" }];
const at = "2026/12/20 12:30:00";
const queries = listResponses();

function rows(key, items) {
  return {
    result: "0", [key]: items,
    paging: { current_page_num: 0, total_page: 1, record_per_page: 10, total_record_num: items.length },
  };
}

function fixture(path, query) {
  switch (path) {
    case "roles": return { result: "0", roles };
    case "user/42": return {
      result: "0", seq_login_id: 42, password_expire: "2027/03/01", delete_flag: "0", remarks: "運用確認用の管理者",
    };
    case "dashboard_user": return rows("user_list", [21, 22, 23].map((id, i) => ({
      seq_user_id: id, mail_address: "sample" + (i + 1) + "@example.com", password_expire: "2027/03/01",
      remarks: "表示確認用", header_flag: i === 1 ? "0" : "1", footer_flag: "0", mask_flag: "0",
      enclosure_char_flag: "1", delete_flag: "0", reg_date: at, update_date: at,
    })));
    case "healthinfo": return rows("health_info_list", [1, 2, 3].map((id, i) => ({
      seq_health_info_id: id, seq_user_id: 20 + id, height: 170, weight: 65 + i, bmi: [22.49, 22.84, 23.18][i],
      standard_weight: 63.58, body_fat_percentage: 20, body_fat_mass: 13 + 0.2 * i, lean_body_mass: 52 + 0.8 * i,
      muscle_mass: 31, waist_circumference: 80, bmi_status: { message: "普通体重" }, health_info_reg_date: at,
    })));
    case "apidata": return rows("api_log_list", [2, 1].map(id => ({
      seq_api_log_id: id, api_name: id === 2 ? "健康情報照会" : "受付", url: "/example", transaction_id: "sample-001",
      http_method: "GET", http_status: id === 2 ? 200 : 302, request_date: "2026/12/20 12:30:0" + id,
      response_date: "2026/12/20 12:30:0" + (id + 1),
    })));
    case "inquiry": return rows("inquiry_list", queries({ method: "GET", path, query }).inquiry_list.slice(0, 3)
      .map((entry, i) => ({
        ...entry, seq_user_id: 21 + i, title: ["履歴の確認方法", "登録内容の変更", "表示設定について"][i],
        body: "過去の記録を日付で絞り込む方法を教えてください。", reg_date: at, update_date: at,
        ...(i ? { responder_login_id: 42 } : {}),
      })));
    case "inquiry/status": return queries({ method: "GET", path, query });
    case "news": return rows("news_list", [{
      seq_news_info_id: 1, date: "2026/12/20", title: "年末のサポート窓口", tag: { name: "ご案内", color: "blue" },
      detail: "年末の受付時間は通常と異なります。お問い合わせはフォームからお送りください。",
    }]);
    case "note": return rows("note_list", [{
      seq_root_user_note_info_id: 1, seq_login_id: 42, title: "月次点検",
      detail: "月末に実行ログと問い合わせの対応状況を確認する。", reg_date: at, update_date: at,
    }]);
    case "job": return rows("job_list", [
      { job_instance_id: 1, job_name: "日次集計", start_time: at, end_time: "2026/12/20 12:30:10", status: "COMPLETED",
        parameter_list: [{ name: "day", value: "20" }, { name: "area", value: "A" }, { name: "target", value: "all" }] },
      { job_instance_id: 2, job_name: "確認用ジョブ", start_time: at, end_time: "2026/12/20 12:30:08", status: "FAILED" },
    ]);
  }
}

// セッション発行とログインは RootSessionPlaywrightIT へ送る。権限の表示例は本人確認後の応答だけで切り替える。
export async function prepare({ page, baseURL, name }) {
  const api = process.env.NUXT_PUBLIC_API_BASE_URL;
  const displayRoles = { reader: [roles[1]], denied: [], admin: roles }[name];
  const headers = { "access-control-allow-origin": baseURL, "access-control-allow-credentials": "true" };
  await page.route(api + "**", async route => {
    const req = route.request();
    const url = new URL(req.url());
    const path = url.pathname.slice(new URL(api).pathname.length);
    if (req.method() === "OPTIONS" || path === "login") return route.fallback();
    if (req.method() === "POST" && path === "user" && name === "entry") {
      return route.fulfill({ headers, json: { result: "0", seq_login_id: 42 } });
    }
    if (req.method() === "PUT" && path === "user/42" && name === "admin") {
      return route.fulfill({ headers, json: { result: "0" } });
    }
    if (req.method() !== "GET") return route.abort();
    if (path === "session" && displayRoles) {
      const response = await route.fetch({ maxRedirects: 0 });
      const json = await response.json();
      if (response.ok() && String(json.seq_login_id) === "42") json.roles = displayRoles;
      return route.fulfill({ response, json });
    }
    const json = fixture(path, url.search);
    return json ? route.fulfill({ headers, json }) : route.fallback();
  });
}
