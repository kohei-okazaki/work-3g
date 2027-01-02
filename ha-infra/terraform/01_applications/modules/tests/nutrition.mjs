// terraform test -verbose -json のモック結果だけを入力とし、定時起動引数・権限・失敗通知を検証する。
import assert from "node:assert/strict";
import { createInterface } from "node:readline";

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
const schedules = [
  ["nutrition", 1, "NutritionImportContainer", "nutritionImportBatchJob"],
  ["nutrition_export", 3, "NutritionExportContainer", "dailyAnalysisJobSet"],
];
const tasks = schedules.map(([task, hour, container, job], index) => {
  const schedule = resources.get("aws_scheduler_schedule.nutrition[" + index + "]");
  const [target] = schedule.target;
  const [ecs] = target.ecs_parameters;
  assert.equal(schedule.schedule_expression, "cron(0 " + hour + " * * ? *)");
  assert.equal(schedule.schedule_expression_timezone, "Asia/Tokyo");
  assert.equal(ecs.launch_type, "FARGATE");
  assert.equal(ecs.task_count, 1);
  assert.equal(ecs.task_definition_arn, resources.get("aws_ecs_task_definition." + task + "[0]").arn);
  assert.equal(ecs.network_configuration[0].assign_public_ip, true);
  assert.equal(target.retry_policy[0].maximum_event_age_in_seconds, 3600);
  assert.ok(target.input.includes("<aws.scheduler.scheduled-time>"));
  assert.deepEqual(JSON.parse(target.input).containerOverrides, [{
    name: container,
    command: ["--spring.batch.job.name=" + job, "run.id=scheduled", "scheduledTime=<aws.scheduler.scheduled-time>"],
  }]);
  return ecs.task_definition_arn;
});
const [target] = resources.get("aws_scheduler_schedule.nutrition[0]").target;
assert.ok(![...resources.keys()].some(key => key.startsWith("aws_sfn_state_machine.nutrition")));
const [trust] = JSON.parse(resources.get("aws_iam_role.nutrition_events[0]").assume_role_policy).Statement;
assert.equal(trust.Principal.Service, "scheduler.amazonaws.com");
assert.equal(trust.Condition.ArnEquals["aws:SourceArn"], resources.get("aws_scheduler_schedule_group.nutrition[0]").arn);
assert.equal(trust.Condition.StringEquals["aws:SourceAccount"], "123456789012");
const permissions = JSON.parse(resources.get("aws_iam_role_policy.nutrition_events[0]").policy).Statement;
assert.deepEqual(permissions.map(p => p.Action), ["ecs:RunTask", "iam:PassRole", "sqs:SendMessage"]);
assert.deepEqual(permissions[0].Resource, tasks);
assert.equal(permissions[0].Condition.ArnEquals["ecs:cluster"], target.arn);
assert.deepEqual(permissions[1].Resource, ["execution", "task", "export"].map(role => resources.get("aws_iam_role.nutrition_" + role + "[0]").arn));
assert.equal(permissions[1].Condition.StringEquals["iam:PassedToService"], "ecs-tasks.amazonaws.com");
assert.equal(permissions[2].Resource, target.dead_letter_config[0].arn);
const stopped = JSON.parse(resources.get("aws_cloudwatch_event_rule.nutrition_failure[0]").event_pattern);
assert.deepEqual(stopped.source, ["aws.ecs"]);
assert.deepEqual(stopped.detail.clusterArn, [target.arn]);
assert.deepEqual(stopped.detail.lastStatus, ["STOPPED"]);
assert.equal(stopped.detail.taskDefinitionArn.length, 2);
assert.deepEqual(stopped.detail.$or, [
  { stopCode: [{ "anything-but": "EssentialContainerExited" }] },
  { containers: { exitCode: [{ numeric: ["<", 0] }, { numeric: [">", 0] }, { exists: false }] } },
]);
const bucket = "test-app-data";
const file = "20260327-mxt_kagsei-mext-000029402_02.xlsx";
function allowedS3(address) {
  const grants = JSON.parse(resources.get(address).policy).Statement;
  return grants.flatMap(s => [s.Action].flat().filter(a => a.startsWith("s3:") && s.Effect === "Allow")
    .map(action => [action, s.Resource]));
}
const inputArn = "arn:aws:s3:::" + bucket + "/foods/import/" + file;
const outputKeys = [
  "food_category.csv.gz", "food.csv.gz", "nutrient.csv.gz", "food_nutrition.csv.gz",
].map(name => "analysis/????????/" + name);
const arn = key => "arn:aws:s3:::" + bucket + "/" + key;
const outputArn = outputKeys.map(arn);
assert.deepEqual(allowedS3("aws_iam_role_policy.nutrition_upload[0]"), [["s3:PutObject", inputArn]]);
assert.deepEqual(allowedS3("aws_iam_role_policy.nutrition_task[0]"),
  [["s3:GetObject", inputArn], ["s3:ListBucket", "arn:aws:s3:::" + bucket]]);
const read = JSON.parse(resources.get("aws_iam_role_policy.nutrition_task[0]").policy).Statement;
assert.equal(read[2].Condition.StringEquals["s3:prefix"], "foods/import/" + file);
const upload = JSON.parse(resources.get("aws_iam_role_policy.nutrition_upload[0]").policy).Statement;
for (const [grant, action] of [[upload[1], "kms:GenerateDataKey"], [read[1], "kms:Decrypt"]]) {
  assert.equal(grant.Action, action);
  assert.equal(grant.Condition.StringLike["kms:EncryptionContext:aws:s3:arn"], inputArn);
}
const failure = resources.get("aws_cloudwatch_event_rule.nutrition_failure[0]");
const alarm = resources.get('aws_cloudwatch_metric_alarm.nutrition["MatchedEvents"]');
const topic = resources.get("aws_sns_topic.nutrition[0]").arn;
assert.equal(alarm.dimensions.RuleName, failure.name);
assert.equal(alarm.namespace, "AWS/Events");
assert.equal(alarm.metric_name, "MatchedEvents");
assert.equal(alarm.threshold, 0);
assert.deepEqual(alarm.alarm_actions, [topic]);
assert.deepEqual(resources.get("aws_chatbot_slack_channel_configuration.nutrition[0]").sns_topic_arns, [topic]);
assert.ok(!resources.has("aws_iam_role_policy_attachment.nutrition_link[0]"));
const daily = "aws_iam_role_policy.daily_analysis[0]";
const dailyArn = ["health_info", "user", "api_log", "batch_log"].map(file => arn("analysis/????????/" + file + ".csv.gz"));
assert.deepEqual(allowedS3(daily), [["s3:PutObject", dailyArn], ["s3:PutObjectAcl", dailyArn]]);
const dailyGrants = JSON.parse(resources.get(daily).policy).Statement;
assert.deepEqual(dailyGrants[1].Condition.StringLike["kms:EncryptionContext:aws:s3:arn"], dailyArn);
assert.equal(dailyGrants[2].Resource, "arn:aws:ssm:ap-northeast-1:123456789012:parameter/dev/slack_token");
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

console.log("PASS nutrition schedule, ECS arguments, IAM, S3 keys and failure monitoring");
