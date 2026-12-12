"""Fetch pinned build components for the standalone Linux Android build."""

import hashlib
import os
import shutil
import subprocess
import urllib.request
from pathlib import Path

os.chdir(Path(__file__).resolve().parents[1])
here = Path("sdk")
here.mkdir(exist_ok=True)
google = "https://dl.google.com/android/repository/"
maven = "https://repo.maven.apache.org/maven2/"
packages = (
    (
        google + "build-tools_r35_linux.zip",
        "bd3a4966912eb8b30ed0d00b0cda6b6543b949d5ffe00bea54c04c81e1561d88",
        "android-15/aapt2",
    ),
    (
        google + "platform-37.0_r02.zip",
        "840b23e827f96e64aea4c89a1194aac3dc5f6bad37edb231c5c795d890330e8d",
        "android-37.0/android.jar",
    ),
    (
        maven + "org/eclipse/jdt/ecj/3.39.0/ecj-3.39.0.jar",
        "01f5a92ac19bb2b3bf85e295a68f2c73c264369109158b566ce9b490af982948",
        None,
    ),
    (
        maven + "org/jsoup/jsoup/1.20.1/jsoup-1.20.1.jar",
        "c9bb7b2c0f4955fc785a55c054a3d6a5b173b90ea4ac8866d7b1a616e38491cd",
        None,
    ),
    (
        maven + "com/google/zxing/core/3.5.3/core-3.5.3.jar",
        "8d8064c1636fdaef7189dd9055c7d59950a8940a12f2293956446ec3c109fd82",
        None,
    ),
    (
        maven + "org/json/json/20240303/json-20240303.jar",
        "3cf6cd6892e32e2b4c1c39e0f52f5248a2f5b37646fdfbb79a66b46b618414ed",
        None,
    ),
)
for url, expected, target in packages:
    path = here / url.split("/")[-1]
    download = not path.exists()
    temp = path.with_suffix(".download") if download else path
    if download:
        with urllib.request.urlopen(url, timeout=180) as remote, temp.open("wb") as out:
            if remote.headers.get("content-encoding", "").lower() == "gzip":
                import gzip

                with gzip.GzipFile(fileobj=remote) as stream:
                    shutil.copyfileobj(stream, out)
            else:
                shutil.copyfileobj(remote, out)
    with temp.open("rb") as file:
        actual = hashlib.file_digest(file, "sha256").hexdigest()
    if actual != expected:
        raise ValueError(f"SHA-256 mismatch for {path.name}. Got {actual}.")
    if download:
        temp.rename(path)
    if target and not (here / target).exists():
        subprocess.run(["unzip", "-qn", str(path), "-d", str(here)], check=True)
    print("Verified", path.name)
