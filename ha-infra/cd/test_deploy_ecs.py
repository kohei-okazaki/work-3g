"""Regression tests for the Commands deployment, without AWS credentials."""

import subprocess
import unittest
from copy import deepcopy
from unittest.mock import patch

import deploy_ecs

IMAGE = "registry.example/ha-api:dev-00000000-0000-0000-0000-000000000001"
ALB = {
    "targetGroupArn": "api-group",
    "containerName": "ApiContainer",
    "containerPort": 8081,
}


def target(ip, state="healthy", port=8081):
    return {"Target": {"Id": ip, "Port": port}, "TargetHealth": {"State": state}}


class DeployTest(unittest.TestCase):
    def setUp(self):
        self.task = {
            "family": "api",
            "revision": 1,
            "status": "ACTIVE",
            "taskDefinitionArn": "api:1",
            "executionRoleArn": "execution-role",
            "containerDefinitions": [
                {
                    "name": "ApiContainer",
                    "image": "registry.example/ha-api:dev",
                    "cpu": 256,
                },
                {"name": "Sidecar", "image": "registry.example/sidecar:v1"},
            ],
        }
        self.revision = "api:1"
        self.actions = []
        self.registered = None
        self.fail_at = None
        self.desired = 1
        self.bindings = []
        self.targets = [target("10.0.0.1")]
        self.task_revision = "api:2"
        self.after_register = {}
        self.after_wait = {}
        stub = patch.object(deploy_ecs, "aws", side_effect=self.aws)
        stub.start()
        self.addCleanup(stub.stop)

    def aws(self, client, action, *args, request=None):
        self.actions.append(action)
        self.assertEqual(
            client, "elbv2" if action == "describe-target-health" else "ecs"
        )
        if action == self.fail_at:
            raise subprocess.CalledProcessError(1, ["aws", client, action])
        if action == "describe-services":
            return {
                "services": [
                    {
                        "taskDefinition": self.revision,
                        "status": "ACTIVE",
                        "deployments": [{}],
                        "desiredCount": self.desired,
                        "runningCount": self.desired,
                        "pendingCount": 0,
                        "loadBalancers": self.bindings,
                        **(self.after_register if self.registered else {}),
                        **(self.after_wait if "wait" in self.actions else {}),
                    }
                ]
            }
        if action == "describe-task-definition":
            return {
                "taskDefinition": deepcopy(self.task),
                "tags": [{"key": "Project", "value": "test"}],
            }
        if action == "register-task-definition":
            self.registered = request
            return {"taskDefinition": {"taskDefinitionArn": "api:2"}}
        if action == "update-service":
            self.assertEqual(
                args,
                ("--cluster", "test", "--service", "api", "--task-definition", "api:2"),
            )
            self.revision = "api:2"
        elif action == "wait":
            self.assertEqual(args[0], "services-stable")
        elif action == "list-tasks":
            self.assertEqual(
                args,
                (
                    "--cluster",
                    "test",
                    "--service-name",
                    "api",
                    "--desired-status",
                    "RUNNING",
                ),
            )
            return {"taskArns": [f"task-{i + 1}" for i in range(self.desired)]}
        elif action == "describe-tasks":
            self.assertEqual(args[:3], ("--cluster", "test", "--tasks"))
            return {
                "tasks": [
                    {
                        "taskDefinitionArn": self.task_revision,
                        "lastStatus": "RUNNING",
                        "containers": [
                            {
                                "name": "ApiContainer",
                                "networkInterfaces": [
                                    {
                                        "privateIpv4Address": "10.0.0."
                                        + arn.split("-")[1]
                                    }
                                ],
                            }
                        ],
                    }
                    for arn in args[3:]
                ]
            }
        elif action == "describe-target-health":
            self.assertEqual(args, ("--target-group-arn", "api-group"))
            return {"TargetHealthDescriptions": self.targets}
        else:
            self.fail(action)
        return {}

    def deploy(self, image=IMAGE):
        deploy_ecs.deploy("test", "api", "ApiContainer", image)

    def test_updates_only_target_and_keeps_roles_and_tags(self):
        self.deploy()
        self.assertEqual(self.revision, "api:2")
        self.assertEqual(
            self.registered,
            {
                "family": "api",
                "executionRoleArn": "execution-role",
                "containerDefinitions": [
                    {"name": "ApiContainer", "image": IMAGE, "cpu": 256},
                    {"name": "Sidecar", "image": "registry.example/sidecar:v1"},
                ],
                "tags": [{"key": "Project", "value": "test"}],
            },
        )
        self.assertIn("wait", self.actions)
        self.assertNotIn("list-tasks", self.actions)
        self.assertNotIn("describe-target-health", self.actions)

    def test_invalid_artifact_or_wrong_repository(self):
        for image in [
            "",
            "registry.example/ha-api:dev",
            IMAGE.replace("ha-api", "ha-track"),
        ]:
            with self.subTest(image=image), self.assertRaises(ValueError):
                self.deploy(image)
        self.assertNotIn("register-task-definition", self.actions)

    def test_missing_or_duplicate_container(self):
        for count in [0, 2]:
            self.task["containerDefinitions"] = [{"name": "ApiContainer"}] * count
            with self.subTest(count=count), self.assertRaises(ValueError):
                self.deploy()
        self.assertNotIn("register-task-definition", self.actions)

    def test_retry_same_revision(self):
        self.task["containerDefinitions"][0]["image"] = IMAGE
        self.deploy()
        self.assertNotIn("register-task-definition", self.actions)
        self.assertNotIn("update-service", self.actions)
        self.assertIn("wait", self.actions)

    def test_register_failure_stops_deployment(self):
        self.fail_at = "register-task-definition"
        with self.assertRaises(subprocess.CalledProcessError):
            self.deploy()
        self.assertNotIn("update-service", self.actions)

    def test_concurrent_deployment(self):
        for change in [
            {"taskDefinition": "api:3"},
            {"deployments": [{"rolloutState": "IN_PROGRESS"}]},
            {"loadBalancers": [ALB]},
            {"desiredCount": 0},
        ]:
            self.after_register = change
            with self.subTest(change=change), self.assertRaises(ValueError):
                self.deploy()
            self.assertNotIn("update-service", self.actions)
            self.registered = None

    def test_rollback_is_not_a_successful_deployment(self):
        self.after_wait = {"taskDefinition": "api:1"}
        with self.assertRaises(ValueError):
            self.deploy()
        self.assertIn("wait", self.actions)

    def test_unstable_or_changed_service_after_wait(self):
        for change in [
            {"deployments": [{"rolloutState": "FAILED"}]},
            {"runningCount": 0},
            {"pendingCount": 1},
            {"loadBalancers": [ALB]},
            {"desiredCount": 0, "runningCount": 0},
        ]:
            self.after_wait = change
            with self.subTest(change=change), self.assertRaises(ValueError):
                self.deploy()
            self.assertNotIn("describe-target-health", self.actions)
            self.actions.clear()

    def test_zero_desired_only_prepares_revision_even_with_alb(self):
        self.bindings = [ALB]
        self.desired = 0
        with patch("builtins.print") as log:
            self.deploy()
        self.assertEqual(self.revision, "api:2")
        self.assertIn("wait", self.actions)
        self.assertNotIn("list-tasks", self.actions)
        self.assertNotIn("describe-target-health", self.actions)
        log.assert_called_once_with(
            "ECS revision prepared: api:2 (desiredCount=0, runtime not checked)"
        )

    def test_internal_track_has_no_target_group(self):
        self.task["containerDefinitions"][0]["name"] = "TrackContainer"
        with patch("builtins.print") as log:
            deploy_ecs.deploy("test", "api", "TrackContainer", IMAGE)
        self.assertNotIn("describe-target-health", self.actions)
        self.assertIn("application health not checked", log.call_args.args[0])

    def test_all_current_targets_healthy_after_wait(self):
        self.desired = 2
        self.bindings = [ALB]
        self.targets += [target("10.0.0.2"), target("10.0.0.3", "draining")]
        self.deploy()
        self.assertLess(
            self.actions.index("wait"), self.actions.index("describe-target-health")
        )

    def test_retry_checks_targets_without_registering_another_revision(self):
        self.task["containerDefinitions"][0]["image"] = IMAGE
        self.task_revision = self.revision
        self.bindings = [ALB]
        self.deploy()
        self.assertNotIn("register-task-definition", self.actions)
        self.assertNotIn("update-service", self.actions)
        self.assertIn("describe-target-health", self.actions)

    def test_missing_or_unhealthy_target_not_masked_by_previous_revision(self):
        self.bindings = [ALB]
        self.desired = 2
        for other in [
            [],
            [target("10.0.0.2", "unhealthy")],
            [target("10.0.0.2", "initial")],
            [target("10.0.0.2", port=80)],
        ]:
            self.targets = [target("10.0.0.1"), target("10.0.0.3"), *other]
            with (
                self.subTest(other=other),
                self.assertRaisesRegex(ValueError, "Not all"),
            ):
                self.deploy()

    def test_wrong_task_revision(self):
        self.task_revision = "api:1"
        self.bindings = [ALB]
        with self.assertRaisesRegex(ValueError, "revision"):
            self.deploy()
        self.assertNotIn("describe-target-health", self.actions)

    def test_health_check_error_propagates(self):
        self.fail_at = "describe-target-health"
        self.bindings = [ALB]
        with (
            patch("builtins.print") as log,
            self.assertRaises(subprocess.CalledProcessError),
        ):
            self.deploy()
        log.assert_not_called()


if __name__ == "__main__":
    unittest.main()
