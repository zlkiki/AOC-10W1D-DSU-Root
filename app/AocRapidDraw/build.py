#!/usr/bin/env python3
"""AOC RapidDraw PoC APK build without Gradle (Android SDK build-tools + JDK)."""
import os
import shutil
import subprocess
import sys
import zipfile
from pathlib import Path

HERE = Path(__file__).resolve().parent


def find_sdk() -> Path:
    for c in (os.environ.get("ANDROID_SDK"), os.environ.get("ANDROID_HOME"),
              "F:/Android/Sdk", "D:/Android/Sdk"):
        if c and Path(c).exists():
            return Path(c)
    sys.exit("ANDROID_SDK not found")


def find_java() -> Path:
    for c in (os.environ.get("JAVA_HOME"),
              r"C:\Program Files\Eclipse Adoptium\jdk-21.0.12.101-hotspot",
              "C:/tools/jdk-21"):
        if c and Path(c).exists():
            return Path(c)
    sys.exit("JAVA_HOME not found")


SDK = find_sdk()
BT = SDK / "build-tools" / ("35.0.0" if (SDK / "build-tools" / "35.0.0").exists() else "34.0.0")
JAR = SDK / "platforms" / "android-30" / "android.jar"
JAVA_HOME = find_java()
EXE = ".exe" if os.name == "nt" else ""
BAT = ".bat" if os.name == "nt" else ""


def run(*cmd):
    print("+", " ".join(str(c) for c in cmd), flush=True)
    subprocess.run([str(c) for c in cmd], check=True)


def main():
    out = Path(sys.argv[1]) if len(sys.argv) > 1 else HERE / "out"
    ks = Path(os.environ.get("KEYSTORE", str(out / "debug.keystore")))
    pw = os.environ.get("KEYSTORE_PASS", "android")
    b = out / "build"
    shutil.rmtree(b, ignore_errors=True)
    (b / "gen").mkdir(parents=True)
    (b / "classes").mkdir()

    run(BT / f"aapt2{EXE}", "compile", "--dir", HERE / "res", "-o", b / "res.zip")
    run(BT / f"aapt2{EXE}", "link", "-I", JAR, "--manifest", HERE / "AndroidManifest.xml",
        "--java", b / "gen", "-o", b / "base.apk", b / "res.zip")

    srcs = [str(p) for p in (HERE / "src").rglob("*.java")] + [str(p) for p in (b / "gen").rglob("*.java")]
    run(JAVA_HOME / "bin" / f"javac{EXE}", "-encoding", "UTF-8", "-source", "11", "-target", "11",
        "-classpath", JAR, "-Xlint:-options", "-d", b / "classes", *srcs)

    classes_jar = b / "classes.jar"
    with zipfile.ZipFile(classes_jar, "w", zipfile.ZIP_DEFLATED) as z:
        for p in (b / "classes").rglob("*.class"):
            z.write(p, p.relative_to(b / "classes").as_posix())
    run(BT / f"d8{BAT}", "--release", "--min-api", "30", "--lib", JAR, "--output", b, classes_jar)

    shutil.copy(b / "base.apk", b / "unsigned.apk")
    with zipfile.ZipFile(b / "unsigned.apk", "a") as z:
        z.write(b / "classes.dex", "classes.dex")
    run(BT / f"zipalign{EXE}", "-f", "-p", "4", b / "unsigned.apk", b / "aligned.apk")

    ks.parent.mkdir(parents=True, exist_ok=True)
    if not ks.exists():
        run(JAVA_HOME / "bin" / f"keytool{EXE}", "-genkeypair", "-keystore", ks,
            "-storepass", pw, "-keypass", pw, "-alias", "androiddebugkey",
            "-keyalg", "RSA", "-keysize", "2048", "-validity", "10000",
            "-dname", "CN=Android Debug,O=Android,C=US")

    apk = out / "AocRapidDraw.apk"
    run(BT / f"apksigner{BAT}", "sign", "--ks", ks, "--ks-pass", f"pass:{pw}",
        "--ks-key-alias", "androiddebugkey", "--key-pass", f"pass:{pw}",
        "--out", apk, b / "aligned.apk")
    shutil.rmtree(b, ignore_errors=True)
    print(f"OK: {apk} ({apk.stat().st_size} bytes)")


if __name__ == "__main__":
    main()
