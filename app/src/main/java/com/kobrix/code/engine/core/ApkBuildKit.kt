package com.kobrix.code.engine.core

import java.io.File

/**
 * Ported from AgentMT core (`ApkBuildKit.kt`):
 * Installs OpenJDK 17, Gradle 8.9, Android SDK platform 35 + build-tools 35,
 * and static ARM64 aapt2 inside Ubuntu PRoot so Android apps can compile right on the phone.
 */
object ApkBuildKit {
    const val TITLE = "On-Device Android APK Build Kit"
    const val SDK = "/opt/android-sdk"
    const val BUILD_TOOLS = "35.0.0"

    fun isInstalled(ubuntuRootfsDir: File): Boolean =
        File(ubuntuRootfsDir, "opt/android-sdk/.kobrix-ready").exists()

    fun versionsSummary(ubuntuRootfsDir: File): String =
        runCatching { File(ubuntuRootfsDir, "opt/android-sdk/.kobrix-ready").readText().trim() }
            .getOrDefault("Not installed")

    val installScript: String = """
set -e
step() { echo "##STEP ${'$'}1/7 ${'$'}2"; }
step 1 "Installing OpenJDK 17, unzip, curl, git"
if command -v apt-get >/dev/null 2>&1; then
  export DEBIAN_FRONTEND=noninteractive
  mkdir -p /etc/apt/apt.conf.d
  printf 'APT::Sandbox::User "root";\nAcquire::Retries "3";\n' > /etc/apt/apt.conf.d/99kobrix-proot
  apt-get update -qq
  apt-get install -y -qq --no-install-recommends openjdk-17-jdk-headless unzip curl git ca-certificates
else
  apk add --no-cache openjdk17-jdk unzip curl git bash
fi
JH=${'$'}(dirname ${'$'}(dirname ${'$'}(readlink -f ${'$'}(command -v javac))))
mkdir -p /opt && cd /opt
step 2 "Installing Gradle 8.9"
if [ ! -x /opt/gradle/bin/gradle ]; then
  curl -fsSL --retry 3 -o gradle.zip https://services.gradle.org/distributions/gradle-8.9-bin.zip
  rm -rf gradle-8.9 && unzip -q -o gradle.zip && rm -f gradle.zip && rm -rf gradle && mv gradle-8.9 gradle
fi
S=$SDK
mkdir -p ${'$'}S/platforms ${'$'}S/build-tools ${'$'}S/licenses
step 3 "Installing Android SDK platform 35"
if [ ! -f ${'$'}S/platforms/android-35/android.jar ]; then
  curl -fsSL --retry 3 -o p.zip https://dl.google.com/android/repository/platform-35_r02.zip
  rm -rf ptmp && mkdir ptmp && unzip -q -o p.zip -d ptmp && rm -rf ${'$'}S/platforms/android-35 && mv ptmp/* ${'$'}S/platforms/android-35 && rm -rf p.zip ptmp
fi
step 4 "Installing Android build-tools $BUILD_TOOLS"
if [ ! -f ${'$'}S/build-tools/$BUILD_TOOLS/source.properties ]; then
  curl -fsSL --retry 3 -o bt.zip https://dl.google.com/android/repository/build-tools_r35_linux.zip
  rm -rf btmp && mkdir btmp && unzip -q -o bt.zip -d btmp && rm -rf ${'$'}S/build-tools/$BUILD_TOOLS && mv btmp/* ${'$'}S/build-tools/$BUILD_TOOLS && rm -rf bt.zip btmp
fi
step 5 "Installing ARM64 static aapt2 & zipalign"
curl -fsSL --retry 3 -o arm.zip https://github.com/lzhiyong/android-sdk-tools/releases/download/35.0.2/android-sdk-tools-static-aarch64.zip
rm -rf armtmp && mkdir armtmp && unzip -q -o arm.zip -d armtmp
cp armtmp/build-tools/* ${'$'}S/build-tools/$BUILD_TOOLS/ && chmod +x ${'$'}S/build-tools/$BUILD_TOOLS/*
rm -rf arm.zip armtmp
printf "\n24333f8a63b6825ea9c5514f83c2829b004d1fee\n84831b9409646a918e30573bab4c9c91346d8abd\nd56f5187479451eabf01fb78af6dfcb131a6481e" > ${'$'}S/licenses/android-sdk-license
step 6 "Configuring Gradle environment"
cat > /etc/profile.d/android.sh <<EOF
export JAVA_HOME=${'$'}JH
export ANDROID_HOME=$SDK
export ANDROID_SDK_ROOT=$SDK
export GRADLE_HOME=/opt/gradle
export PATH=/opt/gradle/bin:${'$'}JH/bin:\${'$'}PATH
EOF
mkdir -p /root/.gradle
cat > /root/.gradle/gradle.properties <<EOF
android.aapt2FromMavenOverride=$SDK/build-tools/$BUILD_TOOLS/aapt2
org.gradle.jvmargs=-Xmx1536m -Dfile.encoding=UTF-8
kotlin.compiler.execution.strategy=in-process
kotlin.daemon.enabled=false
org.gradle.daemon=false
org.gradle.parallel=false
EOF
step 7 "Verifying APK build tools"
. /etc/profile.d/android.sh || true
J=${'$'}(java -version 2>&1 | head -n 1 || true)
G=${'$'}(gradle --version 2>/dev/null | grep '^Gradle' | head -n 1 || true)
A=${'$'}(${'$'}S/build-tools/$BUILD_TOOLS/aapt2 version 2>&1 | head -n 1 || true)
printf "java: %s\n%s\naapt2: %s\n" "${'$'}J" "${'$'}G" "${'$'}A" > $SDK/.kobrix-ready
echo "##DONE"
""".trimIndent()

    fun promptNote(ubuntuRootfsDir: File): String =
        if (!isInstalled(ubuntuRootfsDir)) "" else """
# On-Device Android Builds
Android APK build tools are ready (JDK 17, Gradle 8.9, SDK platform 35, ARM64 aapt2). Build Android projects with `./gradlew assembleDebug` or `gradle assembleRelease`. ~/.gradle/gradle.properties already sets `android.aapt2FromMavenOverride`.
""".trimIndent()
}
