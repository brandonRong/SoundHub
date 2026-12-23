# SPDX-License-Identifier: GPL-3.0-only
"""Offline Android 15 regression suite. Run after the Android module tests build the debug classes."""
import argparse
import os
from pathlib import Path
import shutil
import subprocess
import zipfile

HERE = Path(__file__).resolve().parent
PKG = "io.github.omegadestroyer.pairfree.island."
MANIFEST = """<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android"
    package="io.github.omegadestroyer.pairfree" android:versionName="1.2" android:versionCode="3">
    <uses-sdk android:minSdkVersion="31" android:targetSdkVersion="35" />
    <uses-permission android:name="android.permission.BLUETOOTH_SCAN" android:usesPermissionFlags="neverForLocation" />
    <uses-permission android:name="android.permission.BLUETOOTH_CONNECT"/>
    <application android:theme="@android:style/Theme.Material.NoActionBar">
        <activity android:name=".island.ActonActivity" android:exported="false"/>
        <activity android:name=".island.MediaActivity" android:exported="false"/>
        <activity android:name=".island.FeedbackActivity" android:exported="false"/>
        <activity android:name=".island.PhotoActivity" android:exported="false"/>
    </application>
</manifest>
"""


def main():
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("--work", required=True, type=Path, help="new, disposable directory for the suite and screenshots")
    cli.add_argument("--android", type=Path, default=HERE.parent / "android", help="Android build tree")
    cli.add_argument("--apk", type=Path, required=True, help="APK providing the actual product images")
    cli.add_argument("--robolectric", type=Path, required=True, help="Robolectric jars, android-all SDK 35 and JUnit 4")
    cli.add_argument("--runtime", type=Path, required=True, help="Kotlin, coroutines, serialization and AndroidX Core jars")
    cli.add_argument("--native", type=Path, required=True, help="Robolectric native runtime distribution jar")
    cli.add_argument("--photos", action="store_true", help="expect the eight optional product photographs")
    cli.add_argument("--connected", action="store_true", help="exercise the real Compose entry with AndroidX runtime jars")
    args = cli.parse_args()
    work = args.work.resolve()
    work.mkdir(parents=True, exist_ok=False)
    sdk = Path(os.environ["ANDROID_HOME"])
    jdk = Path(os.environ["JAVA_HOME"]) / "bin"
    android = args.android.resolve()
    app = android / "app/build/intermediates"
    jars = [
        app / "runtime_app_classes_jar/debug/bundleDebugClassesToRuntimeJar/classes.jar",
        app / "compile_and_runtime_r_class_jar/debug/processDebugResources/R.jar",
        android / "core/build/libs/core.jar",
        android / "protocol/build/libs/protocol.jar",
        args.native.resolve(),
    ]
    skip = {"classes.jar", "R.jar", "core.jar", "protocol.jar"}
    jars.extend(path for path in args.runtime.resolve().glob("*.jar") if path.name not in skip)
    for jar in jars:
        if not jar.is_file():
            raise FileNotFoundError(jar)
    cp = os.pathsep.join(map(str, [work / "classes", *jars, args.robolectric.resolve() / "*"]))

    def run(*parts):
        subprocess.run(list(map(str, parts)), cwd=work, check=True)

    for sub in ("home", "tmp", "res", "assets", "classes/com/android/tools"):
        (work / sub).mkdir(parents=True)
    (work / "classes/com/android/tools/test_config.properties").write_text(
        "android_merged_manifest=AndroidManifest.xml\nandroid_merged_resources=res\n"
        "android_merged_assets=assets\nandroid_resource_apk=app.apk\n"
        "android_custom_package=io.github.omegadestroyer.pairfree\n", encoding="utf-8")
    (work / "AndroidManifest.xml").write_text(MANIFEST, encoding="utf-8")
    if args.connected:
        shutil.copyfile(app / "linked_resources_binary_format/debug/processDebugResources/linked-resources-binary-format-debug.ap_", work / "app.apk")
        shutil.copyfile(app / "merged_manifests/debug/processDebugManifest/AndroidManifest.xml", work / "AndroidManifest.xml")
    else:
        run(sdk / "build-tools/37.0.0/aapt2", "link", "-o", "app.apk", "--manifest",
            "AndroidManifest.xml", "-I", sdk / "platforms/android-37/android.jar")
    with zipfile.ZipFile(args.apk) as release, zipfile.ZipFile(work / "app.apk", "a") as resources:
        for part in release.infolist():
            if part.orig_filename.startswith("assets/devices/") or part.orig_filename == "assets/soundhub-notices.txt":
                resources.writestr(part.orig_filename, release.read(part))
    sources = [HERE / "connected/HeadphoneScreen.java"] if args.connected else sorted(HERE.glob("*.java"))
    run(jdk / "javac", "-J-Duser.language=en", "-encoding", "UTF-8", "-proc:none", "-classpath", cp, "-d", "classes", *sources)
    if not args.connected:
        run(jdk / "java", "-cp", cp, PKG + "ActonChecks")
    tests = ["HeadphoneScreen"] if args.connected else [
        "Preview", "HomeRoutes", "HubRoutes", "SpeakerPreview", "FeatureRoutes", PKG + "ActonBluetooth", PKG + "PhotoChecks",
    ]
    run(jdk / "java", "-Xmx1600m", "-Dfile.encoding=UTF-8", "-Dstdout.encoding=UTF-8",
        "-Duser.home=" + str(work / "home"), "-Djava.io.tmpdir=" + str(work / "tmp"),
        "-Drobolectric.dependency.dir=" + str(args.robolectric.resolve()),
        # Bind Compose delay() to the same virtual clock that drives the main looper.
        "-Dkotlinx.coroutines.main.delay=true",
        "-Drobolectric.offline=true", "-Drobolectric.usePreinstrumentedJars=false",
        "-Dsoundhub.photos=" + str(args.photos).lower(), "-cp", cp, "org.junit.runner.JUnitCore", *tests)


if __name__ == "__main__":
    main()
