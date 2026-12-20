import { useNuxtApp } from "#imports";
import { mountSuspended } from "@nuxt/test-utils/runtime";
import { flushPromises } from "@vue/test-utils";
import { expect } from "vitest";
import UserDataSave from "../../components/user/UserDataSave.vue";
import UserRetrieve from "../../components/user/UserRetrieve.vue";
import UserEdit from "../../pages/user/edit/[seq_login_id].vue";
import { test } from "./apiRequest.mjs";
import { clickButton, inputByLabel } from "./form.mjs";

const token = "Bearer unit-test-token";
const url = "https://example.invalid/api/root/user/42";
const event = "setRetrieveApiResult";

function authorize() {
  const { $store } = useNuxtApp();
  $store.commit("auth/setToken", { seq_login_id: "42", token });
  return $store;
}

function expectUserRequest(apiRequest) {
  expect(apiRequest).toHaveBeenCalledTimes(1);
  const [request] = apiRequest.mock.lastCall;
  expect(request).toMatchObject({ method: "get", url });
  expect(request.headers.get("Authorization")).toBe(token);
}

test("ユーザ編集ではパスワードをマスクし、更新成功後に入力欄を消去する", async ({ apiRequest }) => {
  const store = authorize();
  const roles = [{ value: "01", label: "照会" }];
  store.commit("auth/setUserData", { roles });
  apiRequest
    .mockResolvedValueOnce({ data: { result: "0", roles } })
    .mockResolvedValueOnce({ data: { result: "0" } })
    .mockResolvedValueOnce({ data: { result: "0", roles } });
  const wrapper = await mountSuspended(UserEdit, {
    route: false,
    global: { stubs: { UserRetrieve: true } },
  });
  await wrapper.setData({ editUserForm: { passwordExpire: "2028-02-29" } });
  const input = inputByLabel(wrapper, "更新後パスワード");
  expect(input.attributes("type")).toBe("password");
  await input.setValue("test-password-01");
  const current = inputByLabel(wrapper, "現在のパスワード");
  expect((await wrapper.vm.$refs.editForm.validate()).valid).toBe(false);
  await current.setValue("old");

  await wrapper.vm.updateUser();
  await flushPromises();

  const request = apiRequest.mock.calls.find(([config]) => config.method === "put")?.[0];
  expect(JSON.parse(request.data).password).toBe("test-password-01");
  expect(JSON.parse(request.data).current_password).toBe("old");
  expect(current.element.value).toBe("");
  expect(input.element.value).toBe("");
});

test("編集時はパスワード未指定を許可し、72文字を超えたら更新を送信しない", async ({ apiRequest }) => {
  const roles = [{ value: "01", label: "照会" }];
  authorize().commit("auth/setUserData", { roles });
  apiRequest.mockResolvedValueOnce({ data: { result: "0", roles } });
  const wrapper = await mountSuspended(UserEdit, {
    route: false,
    global: { stubs: { UserRetrieve: true } },
  });
  await wrapper.setData({ editUserForm: { passwordExpire: "2028-02-29" } });
  const field = inputByLabel(wrapper, "更新後パスワード");
  expect((await wrapper.vm.$refs.editForm.validate()).valid).toBe(true);
  await field.setValue("🌸".repeat(71) + "末" + "a");
  await clickButton(wrapper, "更新");

  expect(field.element.closest(".v-input").textContent).toContain("72文字以内");
  expect(apiRequest.mock.calls.map(([config]) => config.method)).toEqual(["get"]);
});

test("ユーザ権限の取得に成功すると権限を保存してtrueを返す", async ({ apiRequest }) => {
  const store = authorize();
  const roles = [{ value: "01", label: "照会" }];
  apiRequest.mockResolvedValueOnce({ data: { result: "0", roles } });
  const wrapper = await mountSuspended(UserDataSave, { route: false });

  await expect(wrapper.vm.save("42")).resolves.toBe(true);

  expectUserRequest(apiRequest);
  expect(store.state.auth.roles).toEqual(roles);
});

test("ユーザ権限APIの業務エラーではfalseを返して保存済みの権限を維持する", async ({ apiRequest }) => {
  const store = authorize();
  const roles = [{ value: "01", label: "照会" }];
  store.commit("auth/setUserData", { roles });
  apiRequest.mockResolvedValueOnce({ data: { result: "1", error: { message: "権限を取得できません" } } });
  const wrapper = await mountSuspended(UserDataSave, { route: false });

  await expect(wrapper.vm.save("42")).resolves.toBe(false);

  expectUserRequest(apiRequest);
  expect(store.state.auth.roles).toEqual(roles);
});

test("ユーザ権限APIに接続できない場合はfalseを返し、空の権限のままとする", async ({ apiRequest }) => {
  const store = authorize();
  apiRequest.mockRejectedValueOnce(new Error("Network Error"));
  const wrapper = await mountSuspended(UserDataSave, { route: false });

  await expect(wrapper.vm.save("42")).resolves.toBe(false);

  expectUserRequest(apiRequest);
  expect(store.state.auth.roles).toEqual([]);
});

test("ユーザ取得の応答で親への出力を更新し、IDと日付を入力欄用の文字列に変換する", async ({ apiRequest }) => {
  authorize();
  const response = Promise.withResolvers();
  apiRequest.mockReturnValueOnce(response.promise);
  const wrapper = await mountSuspended(UserRetrieve, { route: false, props: { seqLoginId: "42" } });
  expectUserRequest(apiRequest);
  const [[output]] = wrapper.emitted(event);
  expect(output).toMatchObject({ result: false, seqLoginId: null, passwordExpire: null });

  response.resolve({
    data: { result: "0", seq_login_id: 42, delete_flag: "0", password_expire: "2028/02/29", remarks: "確認済み" },
  });
  await flushPromises();

  expect(output).toEqual({
    result: true,
    message: null,
    seqLoginId: "42",
    deleteFlag: false,
    passwordExpire: "2028-02-29",
    remarks: "確認済み",
  });
  expect(wrapper.emitted(event)).toHaveLength(1);
});

test("ユーザ取得の業務エラーではAPIのメッセージを親へ伝える", async ({ apiRequest }) => {
  authorize();
  apiRequest.mockResolvedValueOnce({ data: { result: "1", error: { message: "ユーザが見つかりません" } } });
  const wrapper = await mountSuspended(UserRetrieve, { route: false, props: { seqLoginId: "42" } });
  await flushPromises();

  expectUserRequest(apiRequest);
  expect(wrapper.emitted(event)).toEqual([[{
    result: false,
    message: "ユーザが見つかりません",
    seqLoginId: null,
    deleteFlag: false,
    passwordExpire: null,
    remarks: null,
  }]]);
});

test("ユーザ取得の通信エラーでは成功状態にせず、例外のメッセージを親へ伝える", async ({ apiRequest }) => {
  authorize();
  apiRequest.mockRejectedValueOnce(new Error("Network Error"));
  const wrapper = await mountSuspended(UserRetrieve, { route: false, props: { seqLoginId: "42" } });
  await flushPromises();

  expectUserRequest(apiRequest);
  const [[output]] = wrapper.emitted(event);
  expect(output).toMatchObject({ result: false, message: "Error: Network Error" });
});
