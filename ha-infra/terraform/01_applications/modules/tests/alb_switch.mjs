// public_alb.tftest.hcl のモックに限る。値や ARN の一致だけでは置換の有無を判定できない。
import assert from "node:assert/strict";
import { createInterface } from "node:readline";
import { isDeepStrictEqual } from "node:util";

const plans = new Map();
let status;
for await (const line of createInterface({ input: process.stdin })) {
  const event = JSON.parse(line);
  if (event.test_summary) status = event.test_summary.status;
  if (!event.test_plan || !["plan_keep_alb", "plan_stop_alb", "plan_restart_alb"].includes(event["@testrun"])) continue;
  const changes = event.test_plan.resource_changes.filter((r) => r.mode === "managed");
  plans.set(event["@testrun"], new Map(changes.map((r) => [r.address, r.change])));
}
assert.equal(status, "pass", "terraform test の完了結果を確認してください");
assert.equal(plans.size, 3, "public_alb.tftest.hcl の 3 件の plan が必要です");

const targets = ["dashboard", "root_api"];
const alb = new Set(["aws_lb.public[0]", "aws_security_group.public_alb[0]"]);
for (const protocol of ["http", "https"]) {
  alb.add(`aws_lb_listener.public["${protocol}"]`);
  alb.add(`aws_lb_listener_rule.deny_health["${protocol}"]`);
  for (const target of targets) alb.add(`aws_lb_listener_rule.${protocol}["${target}-0"]`);
}
for (const target of targets) {
  alb.add(`aws_lb_target_group.public["${target}"]`);
  alb.add(`aws_route53_record.alb["${target}"]`);
  alb.add(`aws_security_group_rule.from_public_alb["${target}"]`);
}

// 同一設定の再計画でもモックが更新を返す項目は、操作と変更属性の集合で比較する。
// 属性値は出力しない。
function diff(change) {
  const keys = new Set([...Object.keys(change.before), ...Object.keys(change.after)]);
  return [...keys].filter((key) => !isDeepStrictEqual(change.before[key], change.after[key])).sort();
}

const baseline = plans.get("plan_keep_alb");
for (const address of [
  "aws_vpc.main", "aws_db_instance.database", "aws_cloudfront_distribution.root_front[0]",
  "aws_s3_bucket.root_front[0]", "aws_kms_key.root_front[0]", "aws_acm_certificate.alb[0]",
  "aws_acm_certificate.cloudfront[0]", "aws_service_discovery_private_dns_namespace.app",
  ...["api", "root_api", "track"].map((service) => "aws_service_discovery_service." + service),
  ...["api", "track", ...targets].map((service) => "aws_ecs_service." + service),
]) {
  assert(baseline.has(address), address);
}
for (const address of baseline.keys()) assert.doesNotMatch(address, /^aws_(nat_gateway|waf)/);
for (const [name, action] of [["plan_stop_alb", "delete"], ["plan_restart_alb", "create"]]) {
  const plan = plans.get(name);
  assert.deepEqual(new Set(plan.keys()), new Set(baseline.keys()), name);
  for (const address of alb) assert.deepEqual(plan.get(address)?.actions, [action], address);
  for (const [address, change] of plan) {
    if (alb.has(address)) continue;
    assert(["no-op", "update"].includes(change.actions[0]) && change.actions.length === 1, address);
    if (targets.some((target) => address === "aws_ecs_service." + target)) {
      assert.deepEqual(change.actions, ["update"], address);
      assert.deepEqual(diff(change), ["health_check_grace_period_seconds", "load_balancer"], address);
      assert.equal(change.after.desired_count, 1, address);
    } else {
      const original = baseline.get(address);
      assert.deepEqual(change.actions, original.actions, address);
      assert.deepEqual(diff(change), diff(original), address);
    }
  }
  console.log(`PASS ${name}: ${alb.size} ALB resources to ${action}, no replacements`);
}
