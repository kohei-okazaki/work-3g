// ブラウザー回帰テスト専用の応答。ログインと CSRF は既存の共通モックで確認する。
export function listResponses() {
  const statuses = [
    { label: "未対応", value: "00" },
    { label: "対応中", value: "01" },
    { label: "完了", value: "02" },
  ];
  const inquiries = Array.from({ length: 21 }, (_, index) => ({
    seq_inquiry_mng_id: 100 + index,
    seq_user_id: 200 + index,
    status: statuses[index % 3],
    type: { label: index % 2 ? "登録" : "その他" },
    title: index === 20 ? "別ページの質問" : `確認のお願い（${index}）`,
    body: `確認用の本文${index}`,
    reg_date: "2028/01/15 16:00:00",
    update_date: "2028/01/15 17:00:00",
  }));
  const health = {
    seq_health_info_id: 11, seq_user_id: 21, height: 170, weight: 68,
    bmi: 23.53, body_fat_percentage: 18, muscle_mass: 42, waist_circumference: 80,
  };
  const logs = [2, 1].map(id => ({
    seq_api_log_id: id,
    api_name: id === 2 ? "照会" : "受付",
    transaction_id: "example-transaction",
    http_method: "GET",
    http_status: id === 2 ? 302 : 200,
    request_date: `2028/01/03 12:00:0${id}`,
    url: "/example",
  }));
  let notes = [];
  let rejectCreate = true;
  const pageOf = (key, rows, current = 0, total = 1) => ({
    result: "0", [key]: rows, paging: { current_page_num: current, total_page: total },
  });
  return ({ method, path, body, query }) => {
    switch (`${method} ${path}`) {
      case "GET inquiry/status": return { result: "0", statuses };
      case "GET inquiry/notice":
        return { result: "0", count: inquiries.filter(item => item.status.value === "00").length };
      case "GET inquiry": {
        const page = Number(new URLSearchParams(query).get("page"));
        return pageOf("inquiry_list", inquiries.slice(page * 20, page * 20 + 20), page, 2);
      }
      case "PUT inquiry/120":
        inquiries[20].status = statuses.find(option => option.value === body.status);
        inquiries[20].responder_login_id = body.seq_login_id;
        return { result: "0" };
      case "GET apidata": return pageOf("api_log_list", logs);
      case "GET healthinfo": return pageOf("health_info_list", [health]);
      case "PUT healthinfo/11":
        Object.assign(health, body, { bmi: 22.49 });
        return { result: "0" };
      case "GET note": return pageOf("note_list", notes);
      case "POST note":
        if (rejectCreate) {
          rejectCreate = false;
          return { result: "1", errors: [{ message: "登録をやり直してください" }] };
        }
        notes.push({ ...body, seq_root_user_note_info_id: 30 });
        return { result: "0" };
      case "PUT note/30":
        Object.assign(notes[0], body);
        return { result: "0" };
      case "DELETE note/30":
        notes = [];
        return { result: "0" };
    }
  };
}
