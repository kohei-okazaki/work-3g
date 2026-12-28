"""Deploy a scanned image to the existing ECS service without changing its desired count."""

import json
import os
import re
import subprocess
import sys
from pathlib import Path


def aws(*args: str, request: dict | None = None) -> dict:
    command = ["aws", *args, "--output", "json", "--no-cli-pager"]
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


def current_service(cluster: str, service: str) -> dict:
    result = aws(
        "ecs", "describe-services", "--cluster", cluster, "--services", service
    )
    if result.get("failures") or len(result["services"]) != 1:
        raise ValueError("ECS service not found")
    active = result["services"][0]
    if (
        active["status"] != "ACTIVE"
        or len(active["deployments"]) != 1
        or active["deployments"][0].get("rolloutState", "COMPLETED") != "COMPLETED"
    ):
        raise ValueError("ECS service is inactive or its deployment is incomplete")
    return active


def check_targets(cluster: str, service: str, active: dict, container: str) -> None:
    # During deregistration, a previous revision can still have healthy targets.
    task_arns = aws(
        "ecs",
        "list-tasks",
        "--cluster",
        cluster,
        "--service-name",
        service,
        "--desired-status",
        "RUNNING",
    )["taskArns"]
    desired = active["desiredCount"]
    if len(task_arns) != desired:
        raise ValueError("ECS task count changed during health check")

    addresses = set()
    for start in range(0, desired, 100):
        result = aws(
            "ecs",
            "describe-tasks",
            "--cluster",
            cluster,
            "--tasks",
            *task_arns[start : start + 100],
        )
        if result.get("failures"):
            raise ValueError("Failed to describe ECS tasks")
        for task in result["tasks"]:
            if (
                task["lastStatus"] != "RUNNING"
                or task["taskDefinitionArn"] != active["taskDefinition"]
            ):
                raise ValueError("Unexpected ECS task status or revision")
            for item in task["containers"]:
                if item["name"] == container:
                    for interface in item["networkInterfaces"]:
                        addresses.add(interface["privateIpv4Address"])
    if len(addresses) != desired:
        raise ValueError("Cannot identify all running ECS targets")

    for binding in active["loadBalancers"]:
        if binding["containerName"] != container or not binding.get("targetGroupArn"):
            raise ValueError("Unexpected ECS load balancer configuration")
        targets = aws(
            "elbv2",
            "describe-target-health",
            "--target-group-arn",
            binding["targetGroupArn"],
        )["TargetHealthDescriptions"]
        healthy = {
            item["Target"]["Id"]
            for item in targets
            if item["Target"]["Port"] == binding["containerPort"]
            and item["TargetHealth"]["State"] == "healthy"
        }
        if not addresses.issubset(healthy):
            raise ValueError("Not all running ECS targets are healthy")


def deploy(cluster: str, service: str, container: str, image: str) -> None:
    repository, _, tag = image.rpartition(":")
    if not repository or not re.fullmatch(
        r"dev-[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}", tag
    ):
        raise ValueError("Expected a CodeBuild image tag")

    original = current_service(cluster, service)
    revision = original["taskDefinition"]
    result = aws(
        "ecs",
        "describe-task-definition",
        "--task-definition",
        revision,
        "--include",
        "TAGS",
    )
    task = result["taskDefinition"]
    (target,) = [
        item for item in task["containerDefinitions"] if item["name"] == container
    ]
    if target["image"].rpartition(":")[0] != repository:
        raise ValueError(
            "Published repository does not match the current ECS container"
        )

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
        revision = aws("ecs", "register-task-definition", request=task)[
            "taskDefinition"
        ]["taskDefinitionArn"]
        current = current_service(cluster, service)
        if any(
            current.get(key) != original.get(key)
            for key in ("taskDefinition", "desiredCount", "loadBalancers")
        ):
            raise ValueError("ECS service changed during deployment")
        aws(
            "ecs",
            "update-service",
            "--cluster",
            cluster,
            "--service",
            service,
            "--task-definition",
            revision,
        )

    aws("ecs", "wait", "services-stable", "--cluster", cluster, "--services", service)
    active = current_service(cluster, service)
    desired = active["desiredCount"]
    if (
        active["taskDefinition"] != revision
        or desired != original["desiredCount"]
        or active.get("loadBalancers") != original.get("loadBalancers")
        or active["runningCount"] != desired
        or active["pendingCount"] != 0
    ):
        raise ValueError(
            "The service did not stabilize on the requested task definition"
        )
    if desired == 0:
        print(
            f"ECS revision prepared: {revision} (desiredCount=0, runtime not checked)"
        )
    elif active.get("loadBalancers"):
        check_targets(cluster, service, active, container)
        print(f"ECS service stable on {revision}, all current targets healthy")
    else:
        print(
            f"ECS service stable on {revision}, no target group, application health not checked"
        )


if __name__ == "__main__":
    try:
        deploy(
            os.environ["ECS_CLUSTER_NAME"],
            os.environ["ECS_SERVICE_NAME"],
            sys.argv[1],
            Path("image-uri.txt").read_text(encoding="utf-8").strip(),
        )
    except subprocess.CalledProcessError as error:
        sys.exit(f"{error.cmd[1]} {error.cmd[2]} failed (exit {error.returncode})")
