# SPDX-License-Identifier: GPL-3.0-only
"""Review the PairFree release and development branches without merging or updating local refs."""
from __future__ import annotations

import argparse
from pathlib import Path
import re
import subprocess
import sys

ROOT = Path(__file__).resolve().parents[1]
URL = "https://github.com/Omega-Destroyer/PairFree"
SOURCE = ROOT / "android/app/src/main/java/io/github/omegadestroyer/pairfree/island/FeedbackReport.java"
VERSION = re.compile(r"v(\d+)\.(\d+)\.(\d+)")
BRAND = re.compile(r"bose|sony|marshall|acton|jbl|apple|airpods|huawei|freeclip|qc.?earbuds|1000xm3", re.I)
COMMON = re.compile(r"bluetooth|AndroidManifest|/Identify|/EarbudsConnection|/PairFreeApplication|/AppViewModel|/ConnectedScreen|/BrandDriver|/Transport\.|/ui/|/island/|values-zh-rCN|data/(identify|brands)\.json|\.gradle\.kts$", re.I)


def git(*args: str, allow_failure: bool = False) -> str:
    result = subprocess.run(["git", *args], cwd=ROOT, text=True, encoding="utf-8",
                            errors="replace", capture_output=True, timeout=120)
    if result.returncode and not allow_failure:
        raise RuntimeError(result.stderr.strip() or f"git {args[0]} failed")
    return "" if result.returncode else result.stdout.strip()


def number(tag: str) -> tuple[int, ...]:
    match = VERSION.fullmatch(tag)
    if not match:
        raise ValueError(f"不是正式版本标签 {tag}")
    return tuple(int(part) for part in match.groups())


def refs_from(text: str) -> dict[str, str]:
    tags, peeled = {}, {}
    for line in text.splitlines():
        sha, ref = line.split()
        if not re.fullmatch("[0-9a-f]{40}", sha):
            raise ValueError("无效的 Git 引用")
        if ref == "refs/heads/main":
            tags["main"] = sha
        elif ref.startswith("refs/tags/"):
            name = ref[len("refs/tags/"):]
            target = peeled if name.endswith("^{}") else tags
            name = name.removesuffix("^{}")
            if VERSION.fullmatch(name):
                target[name] = sha
    tags.update(peeled)
    if "main" not in tags or len(tags) == 1:
        raise RuntimeError("上游缺少主分支或正式版标签")
    return tags


def ensure(ref: str, sha: str) -> None:
    # Only download missing Git objects. Do not create tags, remote tracking refs or FETCH_HEAD.
    if git("rev-parse", "--verify", f"{sha}^{{commit}}", allow_failure=True) != sha:
        full = "refs/heads/main" if ref == "main" else f"refs/tags/{ref}"
        git("fetch", "--no-tags", "--no-write-fetch-head", "--no-recurse-submodules", URL + ".git", full)
    if git("rev-parse", "--verify", f"{sha}^{{commit}}") != sha:
        raise RuntimeError(f"{ref} 的上游提交已变化，请重新检查")


def classify(paths: list[str]) -> tuple[list[str], list[str], list[str]]:
    devices, shared, other = [], [], []
    for path in paths:
        if not path.startswith(("android/", "data/")):
            continue
        if BRAND.search(path):
            devices.append(path)
        elif COMMON.search(path):
            shared.append(path)
        else:
            other.append(path)
    return devices, shared, other


def review(title: str, start: str, end: str, refs: dict[str, str]) -> None:
    a, b = refs[start], refs[end]
    print(f"\n{title}  {start} → {end}")
    if a == b:
        print("基线一致，无待评估提交。")
        return
    ensure(start, a)
    ensure(end, b)
    merge = git("merge-base", a, b)
    if merge != a:
        raise RuntimeError("上游历史有分歧，需先人工核对共同祖先")
    interval = f"{a}..{b}"
    count = git("rev-list", "--count", interval)
    paths = git("diff", "--name-only", a, b).splitlines()
    devices, shared, other = classify(paths)
    print(f"{count} 个提交，{len(paths)} 个文件。设备相关路径 {len(devices)}，共用路径 {len(shared)}，其余 Android 或数据路径 {len(other)}。")
    print(f"{URL}/compare/{start}...{end}")
    if devices:
        print("建议先核对涉及的协议和设备表，再回归相应型号的连接与控制。")
    elif shared:
        print("未命中目标品牌路径。共用代码有变化，需要复测配对识别、连接与切换。")
    else:
        print("未命中目标品牌或共用路径。仍需留意改名、构建变化和跨目录依赖。")
    for name, group in [("设备", devices), ("共用", shared)]:
        if group:
            subjects = git("log", "-6", "--no-merges", "--format=%h %s", interval, "--", *group)
            print(f"{name}相关提交摘录")
            print(subjects or "仅合并或改名，见完整差异。")
    print("路径分类只用于筛选，完整审查以差异和实测为准。")


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--from-tag", help="从历史正式版开始复盘，例如 v0.24.2")
    parser.add_argument("--local-to", help="离线复盘到本地标签，跳过主分支")
    options = parser.parse_args()
    match = re.search(r'\bBASE = "(v[0-9.]+)"', SOURCE.read_text(encoding="utf-8"))
    if match is None:
        raise RuntimeError("未找到 Android 当前上游基线")
    current = match.group(1)
    start = options.from_tag or current
    number(start)
    if options.local_to:
        end = options.local_to
        number(end)
        refs = {tag: git("rev-parse", "--verify", f"refs/tags/{tag}^{{commit}}") for tag in (start, end)}
    else:
        refs = refs_from(git("ls-remote", URL + ".git", "refs/heads/main", "refs/tags/v*"))
        end = max((ref for ref in refs if ref != "main"), key=number)
    if start not in refs or number(end) < number(start):
        raise RuntimeError("上游标签与当前基线不一致，请核对")
    print(f"声屿采用 {current}。本次检查目标 {end}（{refs[end][:12]}）。")
    print(f"{URL}/releases/tag/{end}")
    review("正式版", start, end, refs)
    if not options.local_to:
        review("主分支预览，尚未纳入正式版", end, "main", refs)
    print("\n本次只生成评估信息，不合并、不推送、不安装。")
    return 0


if __name__ == "__main__":
    try:
        sys.exit(main())
    except (OSError, KeyError, ValueError, RuntimeError, subprocess.TimeoutExpired) as error:
        print(f"检查未完成，不能据此判断已是最新版。{error}", file=sys.stderr)
        sys.exit(2)
