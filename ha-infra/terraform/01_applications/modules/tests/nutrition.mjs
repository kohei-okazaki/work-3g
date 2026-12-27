// terraform test -verbose -json のモック結果だけを入力とし、生成した ASL の式を実行する。
import assert from "node:assert/strict";
import { randomUUID } from "node:crypto";
import { createRequire } from "node:module";
import { createInterface } from "node:readline";

const jsonata = createRequire(import.meta.url)("jsonata");
let resources, summary;
for await (const line of createInterface({ input: process.stdin })) {
  if (!line.includes('"test_state":') && !line.includes('"test_summary":')) continue;
  const event = JSON.parse(line);
  if (event.test_summary) summary = event.test_summary;
  if (event.test_state && event["@testrun"] === "enable_nutrition") {
    resources = new Map(event.test_state.root_module.resources.map(r => [r.address, r.values]));
  }
}
assert.equal(summary?.status, "pass");
const rule = JSON.parse(resources.get("aws_cloudwatch_event_rule.nutrition[0]").event_pattern);
const workflow = JSON.parse(resources.get("aws_sfn_state_machine.nutrition[0]").definition);
const states = workflow.States;
const bucket = "test-app-data";
const file = "20260327-mxt_kagsei-mext-000029402_02.xlsx";
const key = "foods/import/20261222/" + file;
const event = {
  source: "aws.s3", account: "123456789012", "detail-type": "Object Created", id: "event-123",
  detail: { bucket: { name: bucket }, object: { key } },
};
assert.deepEqual(rule, {
  source: [event.source], account: [event.account], "detail-type": [event["detail-type"]],
  detail: { bucket: { name: [bucket] }, object: { key: [{ wildcard: "foods/import/*/" + file }] } },
});
assert.equal(workflow.QueryLanguage, "JSONata");
assert.equal(workflow.StartAt, "CheckObject");
assert.equal(states.RunImport.Resource, "arn:aws:states:::ecs:runTask.sync");
assert.equal(states.RunImport.Arguments.Count, 1);
assert.equal(states.RunImport.Retry[0].MaxAttempts, 2);
assert.deepEqual(states.RunImport.Retry[0].ErrorEquals, ["AmazonECS.Unknown", "ECS.ThrottlingException"]);
assert.equal(states.ReadReceipt.Arguments.Bucket, bucket);
assert.equal(states.RunExport.Resource, states.RunImport.Resource);
assert.equal(states.RunExport.Arguments.Count, 1);
assert.deepEqual(states.RunExport.Arguments.NetworkConfiguration, states.RunImport.Arguments.NetworkConfiguration);
assert.deepEqual(states.RunExport.Retry, states.RunImport.Retry);

// 配置・取込・結果検査・出力の権限と一覧の範囲を分ける。
function allowedS3(address) {
  const grants = JSON.parse(resources.get(address).policy).Statement;
  return grants.flatMap(s => [s.Action].flat().filter(a => a.startsWith("s3:") && s.Effect === "Allow")
    .map(action => [action, s.Resource]));
}
const inputArn = "arn:aws:s3:::" + bucket + "/foods/import/????????/" + file;
const resultArn = "arn:aws:s3:::" + bucket + "/foods/results/*.json";
const outputKeys = [
  "food_category.csv.gz", "food.csv.gz", "nutrient.csv.gz", "food_nutrition.csv.gz",
].map(name => "analysis/????????/" + name);
const arn = key => "arn:aws:s3:::" + bucket + "/" + key;
const outputArn = outputKeys.map(arn);
assert.deepEqual(allowedS3("aws_iam_role_policy.nutrition_upload[0]"), [["s3:PutObject", inputArn]]);
assert.deepEqual(allowedS3("aws_iam_role_policy.nutrition_task[0]"),
  [["s3:GetObject", inputArn], ["s3:PutObject", resultArn]]);
assert.deepEqual(allowedS3("aws_iam_role_policy.nutrition_workflow[0]"), [["s3:GetObject", resultArn]]);
const exportPolicy = "aws_iam_policy.nutrition_export[0]";
assert.deepEqual(allowedS3(exportPolicy), [
  ["s3:ListBucket", "arn:aws:s3:::" + bucket], ["s3:GetObject", outputArn],
  ["s3:PutObject", outputArn], ["s3:PutObject", outputArn],
]);
const grants = JSON.parse(resources.get(exportPolicy).policy).Statement;
assert.deepEqual(grants[0].Condition.StringLike["s3:prefix"], outputKeys);
assert.deepEqual(grants[4].Condition.StringLike["kms:EncryptionContext:aws:s3:arn"], outputArn);
assert.ok(resources.get(exportPolicy).policy.length <= 6144);
for (const role of ["batch", "root"]) {
  const policy = resources.get('aws_iam_role_policy.protect_nutrition["' + role + '"]');
  const [deny] = JSON.parse(policy.policy).Statement;
  assert.equal(deny.Effect, "Deny");
  assert.deepEqual(deny.Resource, [arn("foods/*"), arn("analysis/????????/foods/*"), ...outputArn]);
}
assert.equal(grants[2].Condition.StringEquals["s3:if-none-match"], "*");
assert.equal(grants[3].Condition.Null["s3:if-match"], "false");

const expressions = new Map();
function evaluate(value, input, vars, extra = {}) {
  if (typeof value !== "string" || !value.startsWith("{%")) return value;
  assert(value.endsWith("%}"), "ASL 式の前後に空白を付けない");
  if (!expressions.has(value)) expressions.set(value, jsonata(value.slice(2, -2)));
  // Step Functions の追加関数だけをローカルで補う。
  return expressions.get(value).evaluate({}, {
    parse: JSON.parse, uuid: randomUUID, ...vars,
    states: { input, context: { Execution: { Name: "test-run" } }, ...extra },
  });
}
async function choose(name, input, vars) {
  for (const choice of states[name].Choices) {
    if (await evaluate(choice.Condition, input, vars)) return choice.Next;
  }
  return states[name].Default;
}
async function prepare(input) {
  const entry = await choose(workflow.StartAt, input);
  if (entry === "Ignored") return { entry };
  assert.equal(entry, "PrepareImport");
  const vars = {};
  for (const [name, expr] of Object.entries(states[entry].Assign)) vars[name] = await evaluate(expr, input);
  const next = await choose(states[entry].Next, input, vars);
  if (next !== "RunImport") return { entry: next };
  const override = states[next].Arguments.Overrides.ContainerOverrides[0];
  return { entry: next, vars, args: await evaluate(override.Command, input, vars) };
}

const withObject = changes => ({ ...event, detail: { ...event.detail, object: { ...event.detail.object, ...changes } } });
for (const other of [
  key + ".tmp", key.replace(".xlsx", ".xls"), key.replace("xlsx", "XLSX"), key.replace(file, "~$" + file),
  key.replace(file, "details.xlsx"), key.replace(file, "sub/" + file), key.replace("import/", "import//"),
  "analysis/20261222/food.csv.gz", "analysis/20261222/food_category.csv.gz",
  "analysis/20261222/foods/1/2/" + file, "foods/results/request.json", "monthly/healthinfo/year=2026/test.csv.gz",
  ...["20260229", "21000229", "20260431", "20261601", "20260001", "00000101", "20260100", "1234", "2026abcd"]
    .map(d => key.replace("20261222", d)),
]) assert.equal((await prepare(withObject({ key: other }))).entry, "Ignored", other);
for (const other of [
  { account: "000000000000" }, { source: "other" }, { "detail-type": "Object Deleted" },
  { detail: { ...event.detail, bucket: { name: "elsewhere" } } },
]) assert.equal((await prepare({ ...event, ...other })).entry, "Ignored");
assert.equal((await prepare({ ...event, id: "" })).entry, "InvalidEvent");
assert.equal((await prepare({ ...event, retryOf: "0" })).entry, "InvalidEvent");
for (const date of ["20280229", "20000229", "20260101", "20260430", "20261231"]) {
  const input = await prepare(withObject({ key: key.replace("20261222", date) }));
  assert.equal(input.entry, "RunImport");
  assert.equal(input.vars.targetDate, date);
}
const first = await prepare(event);
assert.equal(first.entry, "RunImport");
for (const value of ["old.1+/=_~-", null, "", "null", "NULL", 3, "v,other", "a".repeat(1025)]) {
  const versioned = await prepare(withObject({ "version-id": value }));
  assert.equal(versioned.entry, "RunImport");
  assert.deepEqual(versioned.args.slice(4), first.args.slice(4));
}
const duplicate = await prepare(event);
assert.notEqual(first.vars.requestId, duplicate.vars.requestId);
assert.deepEqual(first.args.slice(4), duplicate.args.slice(4));
assert(!JSON.stringify(states).includes("version-id"));
assert.equal(resources.has("aws_s3_bucket_versioning.app_data[0]"), false);
assert.equal((await prepare({ ...event, retryOf: "17" })).args.at(-1), "retryOf=17");
const { requestId } = first.vars;
assert.deepEqual(first.args, [
  "--spring.batch.job.name=nutritionImportBatchJob", "run.id=" + requestId, "targetDate=20261222",
  "requestId=" + requestId, "bucketName=" + bucket, "objectKey=" + key, "eventId=event-123",
]);
assert.equal(await evaluate(states.ReadReceipt.Arguments.Key, null, first.vars), "foods/results/" + requestId + ".json");

const exit = result => evaluate(states.RunImport.Output, event, first.vars, { result });
const task = { LastStatus: "STOPPED", StopCode: "EssentialContainerExited", Containers: [{ Name: "NutritionImportContainer", ExitCode: 0 }] };
assert.equal(await choose(states.RunImport.Next, await exit(task)), "ReadReceipt");
assert.equal(await exit({ ...task, StopCode: "TaskFailedToStart" }), "START_FAILED");
assert.equal(await exit({ ...task, LastStatus: "RUNNING" }), "RUN_UNCONFIRMED");
assert.equal(await exit({ ...task, Containers: [{ Name: "NutritionImportContainer" }] }), "RUN_UNCONFIRMED");
for (const result of [{}, { ...task, LastStatus: "RUNNING" }, { ...task, Containers: [{ Name: "NutritionImportContainer", ExitCode: 1 }] }]) {
  assert.equal(await choose(states.RunImport.Next, await exit(result)), "NotifyFailure");
}
for (const [errorOutput, expected] of [
  [{ Error: "AmazonECS.Unknown" }, "START_FAILED"],
  [{ Error: "States.TaskFailed", Cause: '{"StopCode":"TaskFailedToStart"}' }, "START_FAILED"],
  [{ Error: "States.TaskFailed", Cause: '{"Containers":[{"ExitCode":1}]}' }, "JOB_FAILED"],
  [{ Error: "States.Timeout" }, "RUN_UNCONFIRMED"],
]) {
  const onError = states.RunImport.Catch[0];
  assert.equal(onError.Next, "NotifyFailure");
  assert.equal(await evaluate(onError.Output, event, first.vars, { errorOutput }), expected);
  const message = JSON.parse(await evaluate(states.NotifyFailure.Arguments.Message, expected, first.vars));
  assert.equal(message.content.description, expected + " | execution=test-run | requestId=" + requestId);
}
assert.equal(states[states.NotifyFailure.Next].Type, "Fail");
const published = { ...first.vars, status: "PUBLISHED", importId: 41, publishedVersionId: 7 };
const parsed = await evaluate(states.ReadReceipt.Output, null, first.vars, { result: { Body: JSON.stringify(published) } });
assert.equal(await choose(states.ReadReceipt.Next, parsed, first.vars), "CheckPublication");
assert.equal(await choose("CheckPublication", parsed), "RunExport");
const skipped = { ...published, status: "DUPLICATE", publishedVersionId: null };
assert.equal(await choose(states.ReadReceipt.Next, skipped, first.vars), "CheckPublication");
assert.equal(await choose("CheckPublication", skipped), "Duplicate");
for (const patch of [
  { status: "FAILED" }, { status: "DUPLICATE" }, { importId: 0 }, { importId: 0.5 },
  { importId: 2 ** 53 }, { status: "DUPLICATE", publishedVersionId: undefined },
  { requestId: duplicate.vars.requestId }, { targetDate: "20260101" }, { publishedVersionId: null }, { publishedVersionId: "7" },
]) assert.equal(await choose(states.ReadReceipt.Next, { ...published, ...patch }, first.vars), "InvalidReceipt");
assert.equal(states.ReadReceipt.Catch[0].Next, "NotifyFailure");
await assert.rejects(evaluate(states.ReadReceipt.Output, null, first.vars, { result: { Body: "incomplete" } }));
assert.equal(states.ReadReceipt.Catch[0].Output, "RECEIPT_UNAVAILABLE");
assert.equal(states.InvalidReceipt.Next, "NotifyFailure");
assert.equal(states.InvalidEvent.Next, "NotifyFailure");
const output = states.RunExport.Arguments.Overrides.ContainerOverrides[0];
assert.equal(output.Name, "NutritionExportContainer");
const exportVars = { ...first.vars, exportId: await evaluate(states.CheckPublication.Choices[0].Assign.exportId, parsed) };
assert.deepEqual(await evaluate(output.Command, parsed, exportVars), [
  "--spring.batch.job.name=nutritionExportBatchJob", "run.id=" + requestId,
  "importId=41", "publishedVersionId=7", "targetDate=20261222",
]);
const resend = { exportImportId: "41" };
assert.equal(await choose("CheckObject", resend), "PrepareResend");
assert.equal(states.PrepareResend.Next, "RunExport");
const manualVars = { requestId, exportId: await evaluate(states.PrepareResend.Assign.exportId, resend) };
assert.notEqual(await evaluate(states.PrepareResend.Assign.requestId, resend), requestId);
assert.deepEqual(await evaluate(output.Command, resend, manualVars), [
  "--spring.batch.job.name=nutritionExportBatchJob", "run.id=" + requestId, "importId=41",
]);
for (const bad of ["0", "-2", "41,other", "1.5", 1, ["41"]]) {
  assert.equal(await choose("CheckObject", { exportImportId: bad }), "Ignored");
}
for (const csv of ["food_nutrition.csv.gz", "nutrient.csv.gz"]) {
  assert.equal(await choose("CheckObject", { ...withObject({ key: "analysis/20261222/" + csv }),
    exportImportId: "41" }), "Ignored");
}
const exportTask = { ...task, Containers: [{ Name: output.Name, ExitCode: 0 }] };
const exportExit = result => evaluate(states.RunExport.Output, published, first.vars, { result });
assert.equal(await choose(states.RunExport.Next, await exportExit(exportTask)), "Exported");
for (const result of [task, {}, { ...exportTask, LastStatus: "RUNNING" },
  { ...task, Containers: [{ Name: output.Name, ExitCode: 1 }] }]) {
  assert.equal(await choose(states.RunExport.Next, await exportExit(result)), "NotifyFailure");
}
assert.equal(states.RunExport.Catch[0].Next, "NotifyFailure");
for (const [errorOutput, expected] of [
  [{ Error: "AmazonECS.Unknown" }, "EXPORT_START_FAILED"],
  [{ Error: "States.TaskFailed", Cause: '{"Containers":[{"ExitCode":1}]}' }, "EXPORT_JOB_FAILED"],
  [{ Error: "States.Timeout" }, "EXPORT_RUN_UNCONFIRMED"],
]) {
  assert.equal(await evaluate(states.RunExport.Catch[0].Output, published, exportVars, { errorOutput }), expected);
  const message = JSON.parse(await evaluate(states.NotifyFailure.Arguments.Message, expected, exportVars));
  assert.equal(message.content.description, expected + " | execution=test-run | requestId=" + requestId + " | importId=41");
}
assert.equal(states.Exported.Type, "Succeed");
assert.equal(states.Duplicate.Type, "Succeed");
console.log("PASS nutrition events, arguments, ECS exits, receipts and failure notifications");
