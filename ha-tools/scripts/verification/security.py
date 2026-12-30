"""依存・設定・イメージの監査。生の診断や設定値をログ・成果物に含めない。"""

import argparse
import json
import os
import re
import shutil
import subprocess
import sys
import tempfile
import xml.etree.ElementTree as ET
from collections import Counter
from functools import cache
from pathlib import Path
from urllib.request import urlopen

ROOT = Path(__file__).resolve().parents[3]
OUTPUT = ROOT / "target/security"
MODULES = {
    "npm": ("ha-root-front", "ha-docs"),
    "python": ("ha_track", "ha-calc-api"),
    "tools": ("ha-tools/db", "ha-tools/ha-api-test"),
    "iac": ("01_applications", "02_analytics", "cloudformation"),
}
LEVELS = ("low", "medium", "high", "critical", "unknown")


class ScanError(Exception):
    """外部コマンドの出力や URL を含まない診断。"""


def execute(command: list[str]) -> tuple[int, dict]:
    process = subprocess.run(command, cwd=ROOT, capture_output=True, timeout=900, check=False)
    try:
        report = json.loads(process.stdout)
    except ValueError as exc:
        raise ScanError(f"invalid JSON (exit {process.returncode})") from exc
    if not isinstance(report, dict) or "error" in report:
        raise ScanError(f"invalid report (exit {process.returncode})")
    return process.returncode, report


def check_exit(code: int, expected: int) -> None:
    if code != expected:
        raise ScanError(f"unexpected exit {code}, expected {expected}")


def level(value: str) -> str:
    severity = value.lower()
    if severity == "moderate":
        return "medium"
    return severity if severity in LEVELS else "unknown"


def npm(module: str) -> list[dict]:
    code, report = execute(
        [
            shutil.which("npm") or "npm",
            "--prefix",
            module,
            "audit",
            "--json",
            "--package-lock-only",
            "--include=dev",
            "--include=optional",
            "--include=peer",
            "--audit-level=high",
        ]
    )
    metadata = report["metadata"]
    if report["auditReportVersion"] != 2 or metadata["dependencies"]["total"] <= 0:
        raise ScanError("unsupported or empty npm audit")
    findings = []
    for package, item in report["vulnerabilities"].items():
        findings.append(
            {
                "package": package,
                "severity": level(item["severity"]),
                "range": item["range"],
                "via": [v["url"] if isinstance(v, dict) else v for v in item["via"]],
                "fix": item["fixAvailable"],
            }
        )
    counts = Counter(f["severity"] for f in findings)
    summary = metadata["vulnerabilities"]
    if summary["total"] != len(findings) or any(
        counts[level(k)] != summary[k] for k in ("low", "moderate", "high", "critical")
    ):
        raise ScanError("inconsistent npm counts")
    check_exit(code, int(bool(counts["high"] or counts["critical"])))
    return findings


@cache
def advisory(identifier: str) -> str:
    field = "ghsa_id" if identifier.startswith("GHSA-") else "cve_id"
    url = f"https://api.github.com/advisories?{field}={identifier}"
    with urlopen(url, timeout=20) as response:
        matches = json.load(response)
    if not isinstance(matches, list):
        raise ScanError("invalid advisory response")
    return max(
        (level(row["severity"]) for row in matches if row[field] == identifier),
        key=LEVELS.index,
        default="unknown",
    )


def python_packages(module: str) -> list[dict]:
    path = ROOT / module
    files = sorted(path.glob("requirements*.txt"))
    if not files:
        raise ScanError("missing requirements")
    code, report = execute(
        [
            sys.executable,
            "-m",
            "pip_audit",
            "--strict",
            "--format=json",
            "--aliases=on",
            "--desc=off",
            "--progress-spinner=off",
            *[arg for file in files for arg in ("-r", str(file))],
        ]
    )
    dependencies = report["dependencies"]
    if not isinstance(dependencies, list) or not dependencies:
        raise ScanError("empty pip-audit")
    findings = []
    for package in dependencies:
        if (
            "skip_reason" in package
            or not package["name"]
            or not package["version"]
            or not isinstance(package["vulns"], list)
        ):
            raise ScanError("incomplete pip-audit")
        for vuln in package["vulns"]:
            ids = [vuln["id"], *vuln["aliases"]]
            # GHSA とその別名の CVE は同じアドバイザリなので重複照会しない。
            identifiers = [i for i in ids if re.fullmatch(r"GHSA-[a-z0-9-]+", i)]
            if not identifiers:
                identifiers = [i for i in ids if re.fullmatch(r"CVE-\d{4}-\d+", i)]
            severity = max(map(advisory, identifiers), key=LEVELS.index, default="unknown")
            findings.append(
                {
                    "package": package["name"],
                    "version": package["version"],
                    "ids": ids,
                    "severity": severity,
                    "fix": vuln["fix_versions"],
                }
            )
    check_exit(code, int(bool(findings)))
    return findings


def trivy(target: str, image: bool) -> list[dict]:
    flags = ["--format=json", "--exit-code=10", "--ignorefile=", "--timeout=12m"]
    if image:
        command = ["image", "--image-src=docker", "--scanners=vuln"]
    else:
        command = ["config", "--include-non-failures"]
    code, report = execute(["trivy", *command, *flags, target])
    if report["SchemaVersion"] != 2 or not report["Results"]:
        raise ScanError("unsupported or empty Trivy report")
    findings = []
    for result in report["Results"]:
        if image:
            if result["Class"] not in ("os-pkgs", "lang-pkgs"):
                raise ScanError("unexpected image scanner")
            for vuln in result.get("Vulnerabilities", []):
                findings.append(
                    {
                        "id": vuln["VulnerabilityID"],
                        "package": vuln["PkgName"],
                        "version": vuln["InstalledVersion"],
                        "fix": vuln.get("FixedVersion"),
                        "severity": level(vuln["Severity"]),
                    }
                )
        else:
            checks = result["Misconfigurations"]
            if not checks or any(c["Status"] not in ("FAIL", "PASS") for c in checks):
                raise ScanError("incomplete configuration scan")
            for check in checks:
                if check["Status"] == "FAIL":
                    findings.append(
                        {
                            "id": check["ID"],
                            "file": result["Target"],
                            "line": check.get("CauseMetadata", {}).get("StartLine"),
                            "severity": level(check["Severity"]),
                        }
                    )
    check_exit(code, 10 if findings else 0)
    return findings


def iac(module: str) -> list[dict]:
    if module == "cloudformation":
        return trivy("ha-calc-api/template.yaml", False)
    # ローカルの tfvars、state、.terraform は検査環境に渡さない。
    source = ROOT / "ha-infra/terraform" / module
    with tempfile.TemporaryDirectory() as directory:
        for file in source.rglob("*.tf"):
            relative = file.relative_to(source)
            if ".terraform" not in relative.parts:
                dest = Path(directory) / relative
                dest.parent.mkdir(parents=True, exist_ok=True)
                shutil.copyfile(file, dest)
        return trivy(directory, False)


def save(name: str, findings: list[dict], error: str) -> int:
    counts = Counter(item["severity"] for item in findings)
    blocked = any(counts[s] for s in ("high", "critical", "unknown"))
    status = "error" if error else "fail" if blocked else "warn" if findings else "pass"
    message = error or " ".join(f"{s}={counts[s]}" for s in LEVELS)
    print(f"{status.upper()} {name} {message}")
    if os.getenv("GITHUB_ACTIONS") == "true" and status != "pass":
        annotation = "warning" if status == "warn" else "error"
        print(f"::{annotation}::{name} {message}")
    OUTPUT.mkdir(parents=True, exist_ok=True)
    report = {"target": name, "status": status, "error": error, "findings": findings}
    (OUTPUT / f"{name}.json").write_text(json.dumps(report, indent=2) + "\n", encoding="utf-8")
    suite = ET.Element(
        "testsuite", name=name, tests="1", failures=str(int(blocked)), errors=str(int(bool(error)))
    )
    case = ET.SubElement(suite, "testcase", classname="security", name=name)
    if error or blocked:
        ET.SubElement(case, "error" if error else "failure", message=message)
    ET.SubElement(case, "system-out").text = message + "\n" + json.dumps(findings)
    ET.ElementTree(suite).write(OUTPUT / f"{name}.xml", encoding="utf-8")
    return 2 if error else int(blocked)


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("group", choices=[*MODULES, *MODULES["python"], "image", "ha-dashboard"])
    parser.add_argument("image", nargs="?")
    args = parser.parse_args()
    if (args.group == "image") != bool(args.image) or (args.image or "").startswith("-"):
        parser.error("only image requires a local image tag")
    scanners = {
        "npm": npm,
        "ha-dashboard": npm,
        "python": python_packages,
        **dict.fromkeys(MODULES["python"], python_packages),
        "tools": python_packages,
        "iac": iac,
    }
    status = 0
    for module in MODULES.get(args.group, (args.group,)):
        error = ""
        findings = []
        try:
            findings = trivy(args.image, True) if args.image else scanners[args.group](module)
        except ScanError as exc:
            error = str(exc)
        except (
            OSError,
            ValueError,
            KeyError,
            TypeError,
            AttributeError,
            subprocess.SubprocessError,
        ) as exc:
            error = type(exc).__name__
        status = max(status, save(module.replace("/", "-"), findings, error))
    return status


if __name__ == "__main__":
    sys.exit(main())
