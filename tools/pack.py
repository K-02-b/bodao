"""Build an allow-listed source package. Never include a signing key or SDK."""

import os
from hashlib import sha256
from pathlib import Path
from zipfile import ZIP_DEFLATED, ZipFile

os.chdir(Path(__file__).resolve().parents[1])
out = Path("release")
apk = out / "Bodao-Android.apk"
doc = out / "design.html"
checks = out / "android-checks.json"
offline = out / "bodao-offline.html"
source = out / "bodao-source.zip"


def digest(path):
    return sha256(path.read_bytes()).hexdigest()


files = {
    Path(name): Path(name)
    for name in (
        "README.md",
        "LICENSE",
        ".gitattributes",
        ".gitignore",
        "package.json",
        "package-lock.json",
        "tsconfig.json",
        "index.html",
        "server.py",
        "requirements.txt",
        "android/AndroidManifest.xml",
    )
}
for folder, suffixes in (
    ("src", {".ts", ".tsx", ".css"}),
    ("tools", {".cjs", ".mjs", ".py", ".sh"}),
    ("public", {".jpg", ".png", ".svg", ".webmanifest", ".txt"}),
    ("android/src", {".java"}),
    ("android/res", {".xml", ".png"}),
    ("android/tests", {".java", ".xml"}),
    ("android/screenshots", {".png"}),
):
    for path in Path(folder).rglob("*"):
        if path.is_file() and path.suffix in suffixes:
            if path.is_symlink() or path.resolve() != Path.cwd() / path:
                raise ValueError(f"Unexpected symlink {path}")
            files[path] = path

files[doc] = Path("design.html")
files[checks] = Path("android/compatibility.json")
files[offline] = Path("preview/bodao-offline.html")
if digest(apk) not in doc.read_text(encoding="utf-8") or digest(
    apk
) not in checks.read_text(encoding="utf-8"):
    raise ValueError("Run node tools/design.mjs to refresh the APK fingerprint.")
temporary = Path("build/bodao-source.tmp")
temporary.parent.mkdir(exist_ok=True)
with ZipFile(temporary, "w", compression=ZIP_DEFLATED, compresslevel=8) as z:
    for path in sorted(files):
        dest = Path("Bodao") / files[path]
        z.write(path, dest.as_posix())

with ZipFile(temporary, "r") as z:
    bad = z.testzip()
    if bad:
        raise ValueError(f"File failed CRC validation: {bad}")
temporary.replace(source)
license_file = out / "LICENSE"
license_file.write_bytes(Path("LICENSE").read_bytes())
products = (apk, source, doc, offline, checks, license_file, out / "NOTICE.txt")
hashes = "".join(f"{digest(p)}  {p.name}\n" for p in products)
(out / "SHA256SUMS.txt").write_text(hashes, encoding="utf-8")
print("Source package includes", len(files), "files.")
print(hashes, end="")
