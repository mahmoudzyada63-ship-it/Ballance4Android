import os
import sys
import subprocess
import zipfile
import shutil

sys.stdout.reconfigure(encoding='utf-8')

SCRIPT_DIR = os.path.dirname(os.path.abspath(__file__))
PROJECT_DIR = os.path.dirname(SCRIPT_DIR)
APP_DIR = os.path.join(PROJECT_DIR, "android", "app")
WORK_DIR = os.path.dirname(PROJECT_DIR)

BUILD_TEMP = r"D:\temp_ballance_build" if os.path.exists("D:\\") else os.path.join(os.environ.get("TEMP", "C:\\temp"), "ballance_build")

SDK_DIR = os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT") or r"D:\Android\SDK"
BUILD_TOOLS = os.path.join(SDK_DIR, "build-tools", "35.0.0")
AAPT2 = os.path.join(BUILD_TOOLS, "aapt2.exe")
D8 = os.path.join(BUILD_TOOLS, "d8.bat")
ZIPALIGN = os.path.join(BUILD_TOOLS, "zipalign.exe")
APKSIGNER = os.path.join(BUILD_TOOLS, "apksigner.bat")
ANDROID_JAR = os.path.join(SDK_DIR, "platforms", "android-35", "android.jar")
KEYSTORE = os.path.expanduser(r"~\.android\debug.keystore")
JAVA_HOME = os.environ.get("JAVA_HOME") or r"C:\Program Files\Java\jdk-17"
JAVAC = os.path.join(JAVA_HOME, "bin", "javac.exe")

FINAL_APK = os.path.join(WORK_DIR, "Ballance4Android-Test.apk")

print("=== Ballance4Android: Low-Memory Standalone APK Build ===")

if os.path.exists(BUILD_TEMP):
    shutil.rmtree(BUILD_TEMP)
os.makedirs(BUILD_TEMP, exist_ok=True)

# Copy src and res to ASCII temp dir
temp_res = os.path.join(BUILD_TEMP, "res")
shutil.copytree(os.path.join(APP_DIR, "src", "main", "res"), temp_res)

temp_manifest = os.path.join(BUILD_TEMP, "AndroidManifest.xml")
shutil.copyfile(os.path.join(APP_DIR, "src", "main", "AndroidManifest.xml"), temp_manifest)

temp_java = os.path.join(BUILD_TEMP, "java")
shutil.copytree(os.path.join(APP_DIR, "src", "main", "java"), temp_java)

# 1. Compile Resources with aapt2
print("[1/7] Compiling Android resources with aapt2...")
res_zip = os.path.join(BUILD_TEMP, "res.zip")
cmd = [AAPT2, "compile", "--dir", temp_res, "-o", res_zip]
subprocess.run(cmd, check=True)

# 2. Link resources with aapt2
print("[2/7] Linking resources and generating R.java...")
gen_src = os.path.join(BUILD_TEMP, "gen_src")
os.makedirs(gen_src, exist_ok=True)
base_apk = os.path.join(BUILD_TEMP, "base_res.apk")

cmd = [
    AAPT2, "link",
    "-I", ANDROID_JAR,
    "--manifest", temp_manifest,
    "--min-sdk-version", "26",
    "--target-sdk-version", "35",
    "--version-code", "1",
    "--version-name", "0.1.0-prototype",
    "-o", base_apk,
    "--java", gen_src,
    res_zip
]
subprocess.run(cmd, check=True)

# 3. Compile Java classes (Both SDL and Ballance classes)
print("[3/6] Compiling Java classes with javac...")
classes_dir = os.path.join(BUILD_TEMP, "classes")
os.makedirs(classes_dir, exist_ok=True)

java_files = []
for root, _, files in os.walk(gen_src):
    for file in files:
        if file.endswith(".java"):
            java_files.append(os.path.join(root, file))

for root, _, files in os.walk(temp_java):
    for file in files:
        if file.endswith(".java"):
            java_files.append(os.path.join(root, file))

cmd = [
    JAVAC,
    "-cp", ANDROID_JAR,
    "-d", classes_dir,
    "-source", "17",
    "-target", "17",
    "-encoding", "utf-8"
] + java_files
subprocess.run(cmd, check=True)

# 4. Generate DEX bytecode with d8
print("[4/6] Generating DEX bytecode with d8...")
class_files = []
for root, _, files in os.walk(classes_dir):
    for file in files:
        if file.endswith(".class"):
            class_files.append(os.path.normpath(os.path.join(root, file)))

dex_out_dir = os.path.join(BUILD_TEMP, "dex_out")
os.makedirs(dex_out_dir, exist_ok=True)

cmd = [
    D8,
    "--lib", ANDROID_JAR,
    "--min-api", "26",
    "--output", dex_out_dir
] + class_files
subprocess.run(cmd, check=True, shell=True)

# 5. Package APK with native libs
print("[5/6] Packaging APK with prebuilt ARM64 libraries...")
unaligned_apk = os.path.join(BUILD_TEMP, "unaligned.apk")
shutil.copyfile(base_apk, unaligned_apk)

with zipfile.ZipFile(unaligned_apk, "a", compression=zipfile.ZIP_DEFLATED) as apk_zip:
    for dex_file in os.listdir(dex_out_dir):
        if dex_file.endswith(".dex"):
            apk_zip.write(os.path.join(dex_out_dir, dex_file), dex_file)

    jni_source = os.path.join(APP_DIR, "src", "main", "jniLibs", "arm64-v8a")
    for so_file in os.listdir(jni_source):
        if so_file.endswith(".so"):
            apk_zip.write(os.path.join(jni_source, so_file), f"lib/arm64-v8a/{so_file}")

# 6. Zipalign and Sign in pure ASCII directory
print("[6/6] Aligning and signing APK...")
aligned_apk = os.path.join(BUILD_TEMP, "aligned.apk")
signed_temp_apk = os.path.join(BUILD_TEMP, "signed.apk")

cmd = [ZIPALIGN, "-f", "-p", "4", unaligned_apk, aligned_apk]
subprocess.run(cmd, check=True)

cmd = [
    APKSIGNER, "sign",
    "--ks", KEYSTORE,
    "--ks-pass", "pass:android",
    "--ks-key-alias", "androiddebugkey",
    "--out", signed_temp_apk,
    aligned_apk
]
subprocess.run(cmd, check=True, shell=True)

# Verify APK
cmd = [APKSIGNER, "verify", signed_temp_apk]
res = subprocess.run(cmd, capture_output=True, text=True, shell=True)
print("Apksigner verify result:", res.stdout.strip())

# Copy to final destination via Python wide-character support
shutil.copyfile(signed_temp_apk, FINAL_APK)

# Clean up temp directory
shutil.rmtree(BUILD_TEMP, ignore_errors=True)

apk_size_mb = os.path.getsize(FINAL_APK) / (1024 * 1024)
print(f"\n=======================================================")
print(f"SUCCESS! Test APK generated at:")
print(f"  {FINAL_APK}")
print(f"  File size: {apk_size_mb:.2f} MB")
print(f"=======================================================")
