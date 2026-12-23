#!/usr/bin/env python3
"""检查实际 APK 的所有 DEX 与资源表；仅做本地产物检查，不安装或发布。"""

import argparse
import re
import sys
import zipfile


MARKERS = (
    "MockHomeNetworkClient", "Mock offline", "mock_go_offline", "mock_go_online",
    "演示离线加载", "恢复模拟网络", "欢迎使用脚手架", "从这里开始编写业务功能",
)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("apk")
    parser.add_argument("--expect-demo", action="store_true", help="用 Debug APK 验证检测器正向命中")
    args = parser.parse_args()
    found = set()
    with zipfile.ZipFile(args.apk) as apk:
        dex = [name for name in apk.namelist() if re.fullmatch(r"classes\d*\.dex", name)]
        if not dex or "resources.arsc" not in apk.namelist():
            parser.error("输入必须是包含 DEX 和 resources.arsc 的 APK")
        for name in dex + ["resources.arsc"]:
            data = apk.read(name)
            for marker in MARKERS:
                if any(marker.encode(encoding) in data for encoding in ("utf-8", "utf-16le")):
                    found.add(marker)
    if args.expect_demo:
        if {"MockHomeNetworkClient", "mock_go_offline"} <= found:
            print("PASS: Debug 正向对照检测到类与资源标识:", ", ".join(sorted(found)))
            return 0
        print("FAIL: Debug 正向对照缺少预期类/资源标识", file=sys.stderr)
        return 1
    if found:
        print("FAIL: Release 含 Debug 演示标识:", ", ".join(sorted(found)), file=sys.stderr)
        return 1
    print(f"PASS: {len(dex)} 个 DEX 与 resources.arsc 不含 Debug 演示类/文案/资源标识")
    return 0


if __name__ == "__main__":
    sys.exit(main())
