"""Check the merged APK, including permissions contributed by dependencies."""

import argparse
import json
import re
import subprocess
from pathlib import Path
from zipfile import ZipFile


MODULE_ID = "com.pixelbrook.zhiliao"
TARGET = "com.zhihu.android"


def verify(apk: Path, aapt2: str) -> None:
    badging = subprocess.check_output([aapt2, "dump", "badging", str(apk)], encoding="utf-8")
    if not badging.startswith(f"package: name='{MODULE_ID}' "):
        raise ValueError(f"expected standalone module {MODULE_ID}")
    permissions = set(re.findall(r"^uses-permission[^:]*: name='([^']+)'", badging, re.M))
    forbidden = permissions.intersection({
        "android.permission.INTERNET",
        "android.permission.REQUEST_INSTALL_PACKAGES",
        "android.permission.INSTALL_PACKAGES",
    })
    if forbidden:
        raise ValueError(f"unexpected network or installation permissions: {sorted(forbidden)}")

    with ZipFile(apk) as module:
        scope = module.read("META-INF/xposed/scope.list").decode().split()
        if scope != [TARGET]:
            raise ValueError(f"unexpected Xposed scope: {scope}")
        if not module.read("META-INF/xposed/java_init.list").strip():
            raise ValueError("missing Xposed entry point")
        props = module.read("META-INF/xposed/module.prop").decode().splitlines()
        if "staticScope=true" not in props:
            raise ValueError("module scope must be static")
        catalog = json.loads(module.read("assets/compatibility/compatibility-v1.json"))
        if catalog.get("targetPackage") != TARGET or not catalog.get("profiles"):
            raise ValueError("missing built-in Zhihu compatibility profiles")
        if "compatibilityUrl" in catalog:
            raise ValueError("external compatibility URL in bundled profiles")
        for name in module.namelist():
            if re.fullmatch(r"classes\d*\.dex", name):
                dex = module.read(name)
                for marker in (b"/update/update.json", b"/update/update-beta.json",
                               b"compatibility-manifest.json", b"compatibility_config_json_v1"):
                    if marker in dex:
                        raise ValueError(f"module updater marker in {name}: {marker!r}")

    print(f"Verified {MODULE_ID}, scope {TARGET}, {len(catalog['profiles'])} bundled profiles")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("apk", type=Path)
    parser.add_argument("--aapt2", default="aapt2", help="aapt2 executable from Android SDK Build Tools")
    args = parser.parse_args()
    verify(args.apk, args.aapt2)
