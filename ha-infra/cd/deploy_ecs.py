"""Deploy a scanned image to the existing ECS service without changing its desired count."""

import json
import os
import re
import subprocess
import sys
from pathlib import Path


def ecs(*args: str, request: dict | None = None) -> dict:
    command = ["aws", "ecs", *args, "--output", "json", "--no-cli-pager"]
    if request is not None:
        command.extend(["--cli-input-json", "file:///dev/stdin"])
    result = subprocess.run(
        command,
        input=json.dumps(request) if request is not None else None,
        text=True,
        capture_output=True,
        check=True,
    )
    return json.loads(result.stdout) if result.stdout else {}


def current_task(cluster: str, service: str) -> str:
    result = ecs("describe-services", "--cluster", cluster, "--services", service)
    if result.get("failures") or len(result["services"]) != 1:
        raise ValueError("ECS service not found")
    active = result["services"][0]
    if active["status"] != "ACTIVE" or len(active["deployments"]) != 1:
        raise ValueError("ECS service is inactive or another deployment is in progress")
    return active["taskDefinition"]


def deploy(cluster: str, service: str, container: str, image: str) -> None:
    repository, _, tag = image.rpartition(":")
    if not repository or not re.fullmatch(
        r"dev-[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}", tag
    ):
        raise ValueError("Expected a CodeBuild image tag")

    original = current_task(cluster, service)
    result = ecs(
        "describe-task-definition", "--task-definition", original, "--include", "TAGS"
    )
    task = result["taskDefinition"]
    (target,) = [
        item for item in task["containerDefinitions"] if item["name"] == container
    ]
    if target["image"].rpartition(":")[0] != repository:
        raise ValueError(
            "Published repository does not match the current ECS container"
        )

    revision = original
    if target["image"] != image:
        target["image"] = image
        # DescribeTaskDefinition adds read-only fields that RegisterTaskDefinition rejects.
        for field in (
            "taskDefinitionArn",
            "revision",
            "status",
            "requiresAttributes",
            "compatibilities",
            "registeredAt",
            "registeredBy",
            "deregisteredAt",
        ):
            task.pop(field, None)
        task["tags"] = [
            t for t in result["tags"] if not t["key"].lower().startswith("aws:")
        ]
        revision = ecs("register-task-definition", request=task)["taskDefinition"][
            "taskDefinitionArn"
        ]
        if current_task(cluster, service) != original:
            raise ValueError("ECS task definition changed during deployment")
        ecs(
            "update-service",
            "--cluster",
            cluster,
            "--service",
            service,
            "--task-definition",
            revision,
        )

    ecs("wait", "services-stable", "--cluster", cluster, "--services", service)
    if current_task(cluster, service) != revision:
        raise ValueError(
            "The service did not stabilize on the requested task definition"
        )
    print(f"ECS service stable on {revision}")


if __name__ == "__main__":
    try:
        deploy(
            os.environ["ECS_CLUSTER_NAME"],
            os.environ["ECS_SERVICE_NAME"],
            sys.argv[1],
            Path("image-uri.txt").read_text(encoding="utf-8").strip(),
        )
    except subprocess.CalledProcessError as error:
        sys.exit(f"ECS {error.cmd[2]} failed (exit {error.returncode})")
