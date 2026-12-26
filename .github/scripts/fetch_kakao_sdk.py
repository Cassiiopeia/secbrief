#!/usr/bin/env python3
"""Kakao Android SDK 를 로컬 Maven 저장소 폴더로 받기 (#406): 러너에서 devrepo.kakao.com 연결이 자주 끊김

사용: fetch_kakao_sdk.py versions <@react-native-kakao 폴더>   > 캐시 키용 버전 (예: 2.25.1-2.25.1)
      fetch_kakao_sdk.py fetch <@react-native-kakao 폴더> <저장소 폴더>   > 없는 파일만 받음 (재시도)
"""
import hashlib
import json
import sys
import time
import urllib.error
import urllib.request
import xml.etree.ElementTree as ElementTree
from pathlib import Path

REPOSITORY_URL = "https://devrepo.kakao.com/nexus/content/groups/public"
SDK_GROUP = "com.kakao.sdk"
# 설치한 @react-native-kakao 패키지 > 그 패키지가 직접 쓰는 SDK 산출물 (나머지 com.kakao.sdk 의존은 pom 에서 따라감)
ARTIFACT_BY_PACKAGE = {"core": "v2-common", "user": "v2-user"}
MAXIMUM_ATTEMPT_COUNT = 10
RETRY_DELAY_SECONDS = 15
CONNECT_TIMEOUT_SECONDS = 30
POM_NAMESPACE = {"m": "http://maven.apache.org/POM/4.0.0"}


def read_root_artifacts(packages_directory: Path) -> dict:
    """설치된 패키지 > {산출물: SDK 버전} (버전 표는 core 의 package.json 한 곳)"""
    core_package = json.loads((packages_directory / "core" / "package.json").read_text(encoding="utf-8"))
    android_versions = core_package["sdkVersions"]["android"]
    version_by_artifact = {}
    for package_directory in sorted(path for path in packages_directory.iterdir() if path.is_dir()):
        name = package_directory.name
        if name not in ARTIFACT_BY_PACKAGE:
            sys.exit(f"[kakao sdk] unknown package @react-native-kakao/{name}: add it to ARTIFACT_BY_PACKAGE")
        version_by_artifact[ARTIFACT_BY_PACKAGE[name]] = android_versions[name]
    if not version_by_artifact:
        sys.exit("[kakao sdk] no @react-native-kakao package installed")
    return version_by_artifact


def download(url: str) -> bytes:
    """연결 실패면 기다렸다 다시 (404 는 바로 실패)"""
    for attempt in range(1, MAXIMUM_ATTEMPT_COUNT + 1):
        try:
            with urllib.request.urlopen(url, timeout=CONNECT_TIMEOUT_SECONDS) as response:
                return response.read()
        except urllib.error.HTTPError as error:
            if error.code < 500:
                raise
            reason = f"HTTP {error.code}"
        except OSError as error:
            reason = type(error).__name__
        print(f"[kakao sdk] retry {attempt}/{MAXIMUM_ATTEMPT_COUNT} : {reason} : {url}", flush=True)
        time.sleep(RETRY_DELAY_SECONDS)
    sys.exit(f"[kakao sdk] download failed : {url}")


def fetch_file(artifact: str, version: str, file_name: str, repository_directory: Path) -> bytes:
    """파일 1개: 있으면 그대로, 없으면 받아 sha1 대조 후 저장"""
    relative_path = f"{SDK_GROUP.replace('.', '/')}/{artifact}/{version}/{file_name}"
    target = repository_directory / relative_path
    if target.is_file():
        return target.read_bytes()
    content = download(f"{REPOSITORY_URL}/{relative_path}")
    expected_hash = download(f"{REPOSITORY_URL}/{relative_path}.sha1").decode().split()[0]
    if hashlib.sha1(content).hexdigest() != expected_hash:
        sys.exit(f"[kakao sdk] checksum mismatch : {relative_path}")
    target.parent.mkdir(parents=True, exist_ok=True)
    target.write_bytes(content)
    print(f"[kakao sdk] saved : {relative_path}", flush=True)
    return content


def fetch(packages_directory: Path, repository_directory: Path) -> None:
    """루트 산출물 > pom 의 com.kakao.sdk 의존까지 pom·module·aar 저장"""
    pending = list(read_root_artifacts(packages_directory).items())
    done = set()
    while pending:
        artifact, version = pending.pop()
        if (artifact, version) in done:
            continue
        done.add((artifact, version))
        base_name = f"{artifact}-{version}"
        pom = ElementTree.fromstring(fetch_file(artifact, version, f"{base_name}.pom", repository_directory))
        fetch_file(artifact, version, f"{base_name}.module", repository_directory)
        fetch_file(artifact, version, f"{base_name}.aar", repository_directory)
        for dependency in pom.findall("m:dependencies/m:dependency", POM_NAMESPACE):
            if dependency.findtext("m:groupId", namespaces=POM_NAMESPACE) == SDK_GROUP:
                pending.append((dependency.findtext("m:artifactId", namespaces=POM_NAMESPACE),
                                dependency.findtext("m:version", namespaces=POM_NAMESPACE)))


def main(arguments: list) -> None:
    command, packages_directory = arguments[0], Path(arguments[1])
    if command == "versions":
        print("-".join(version for _, version in sorted(read_root_artifacts(packages_directory).items())))
    else:
        fetch(packages_directory, Path(arguments[2]))


if __name__ == "__main__":
    main(sys.argv[1:])
