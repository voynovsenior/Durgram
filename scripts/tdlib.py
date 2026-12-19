"""Fetch the pinned Telegram X Java API and arm64 native libraries."""
import hashlib
import pathlib
import subprocess
import tempfile

REV = "63524bd14bebb9d7f9f04a1747675501ec41ea0a"
RAW = f"https://raw.githubusercontent.com/TGX-Android/tdlib/{REV}/"
MEDIA = f"https://media.githubusercontent.com/media/TGX-Android/tdlib/{REV}/"
OUT = pathlib.Path(__file__).resolve().parents[1] / "app/vendor"

def fetch(url, dest):
    subprocess.run(["curl", "--fail", "--location", "--silent", "--show-error",
                    "--retry", "2", "--output", str(dest), url], check=True)

def install(source, target, binary=False):
    target = OUT / target
    target.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(dir=target.parent) as tmp:
        data = pathlib.Path(tmp) / "download"
        fetch(RAW + source, data)
        if binary:
            pointer = dict(line.split(" ", 1) for line in data.read_text().splitlines())
            digest = pointer["oid"].removeprefix("sha256:")
            if target.exists() and hashlib.sha256(target.read_bytes()).hexdigest() == digest:
                return
            fetch(MEDIA + source, data)
            if hashlib.sha256(data.read_bytes()).hexdigest() != digest:
                raise ValueError(f"TDLib integrity check failed for {source}")
        data.replace(target)

for name in ["Client", "TdApi"]:
    relative = f"java/org/drinkless/tdlib/{name}.java"
    install("src/main/" + relative, relative)
for lib in ["libtdjni", "libcryptox", "libsslx"]:
    prefix = "src/main/libs/arm64-v8a/" if lib == "libtdjni" else "openssl/arm64-v8a/lib/"
    install(prefix + lib + ".so", "jniLibs/arm64-v8a/" + lib + ".so", True)
install("LICENCE", "licenses/TDLib-LICENCE")
fetch("https://raw.githubusercontent.com/openssl/openssl/openssl-3.5.0/LICENSE.txt", OUT / "licenses/OpenSSL-LICENSE")
