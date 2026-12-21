"""Regression tests for the Commands deployment, without AWS credentials."""

import subprocess
import unittest
from unittest.mock import patch

import deploy_ecs

IMAGE = "registry.example/ha-api:dev-00000000-0000-0000-0000-000000000001"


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
        stub = patch.object(deploy_ecs, "ecs", side_effect=self.ecs)
        stub.start()
        self.addCleanup(stub.stop)

    def ecs(self, action, *args, request=None):
        self.actions.append(action)
        if action == self.fail_at:
            raise subprocess.CalledProcessError(1, ["aws", "ecs", action])
        if action == "describe-services":
            return {
                "services": [
                    {
                        "taskDefinition": self.revision,
                        "status": "ACTIVE",
                        "deployments": [{}],
                    }
                ]
            }
        if action == "describe-task-definition":
            return {
                "taskDefinition": self.task,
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
        with patch.object(deploy_ecs, "current_task", side_effect=["api:1", "api:3"]):
            with self.assertRaises(ValueError):
                self.deploy()
        self.assertNotIn("update-service", self.actions)

    def test_rollback_is_not_a_successful_deployment(self):
        with patch.object(
            deploy_ecs, "current_task", side_effect=["api:1", "api:1", "api:1"]
        ):
            with self.assertRaises(ValueError):
                self.deploy()
        self.assertIn("wait", self.actions)


if __name__ == "__main__":
    unittest.main()
