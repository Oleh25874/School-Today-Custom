#!/bin/bash
# Встановлює JDK 21 (Temurin) і Android SDK без Android Studio та без sudo.
# Результат: ~/.jdks/temurin-21 і ~/android-sdk
set -euo pipefail

JDK_DIR="$HOME/.jdks/temurin-21"
SDK_DIR="$HOME/android-sdk"
LOG_PREFIX="[setup]"

if [ ! -x "$JDK_DIR/bin/java" ]; then
  echo "$LOG_PREFIX завантажую Temurin JDK 21 (x64)..."
  mkdir -p "$JDK_DIR"
  curl -fL --retry 3 -o /tmp/temurin21.tar.gz \
    "https://api.adoptium.net/v3/binary/latest/21/ga/mac/x64/jdk/hotspot/normal/eclipse"
  tar xzf /tmp/temurin21.tar.gz -C "$JDK_DIR" --strip-components=1
  rm -f /tmp/temurin21.tar.gz
  # у macOS-архіві Temurin JDK лежить у Contents/Home — піднімаємо нагору
  if [ -x "$JDK_DIR/Contents/Home/bin/java" ]; then
    mv "$JDK_DIR/Contents/Home" "$JDK_DIR.home"
    rm -rf "$JDK_DIR"
    mv "$JDK_DIR.home" "$JDK_DIR"
  fi
else
  echo "$LOG_PREFIX JDK 21 уже на місці"
fi

export JAVA_HOME="$JDK_DIR"
export PATH="$JAVA_HOME/bin:$PATH"
java -version

if [ ! -x "$SDK_DIR/cmdline-tools/latest/bin/sdkmanager" ]; then
  echo "$LOG_PREFIX завантажую Android command-line tools..."
  mkdir -p "$SDK_DIR/cmdline-tools"
  curl -fL --retry 3 -o /tmp/cmdline-tools.zip \
    "https://dl.google.com/android/repository/commandlinetools-mac-11076708_latest.zip"
  rm -rf "$SDK_DIR/cmdline-tools/latest" /tmp/cmdline-tools-unpack
  unzip -q /tmp/cmdline-tools.zip -d /tmp/cmdline-tools-unpack
  mv /tmp/cmdline-tools-unpack/cmdline-tools "$SDK_DIR/cmdline-tools/latest"
  rm -rf /tmp/cmdline-tools.zip /tmp/cmdline-tools-unpack
else
  echo "$LOG_PREFIX cmdline-tools уже на місці"
fi

export ANDROID_HOME="$SDK_DIR"
export ANDROID_SDK_ROOT="$SDK_DIR"

echo "$LOG_PREFIX приймаю ліцензії..."
yes | "$SDK_DIR/cmdline-tools/latest/bin/sdkmanager" --sdk_root="$SDK_DIR" --licenses >/dev/null

echo "$LOG_PREFIX встановлюю platform-tools, platforms;android-35, build-tools;35.0.0"
"$SDK_DIR/cmdline-tools/latest/bin/sdkmanager" --sdk_root="$SDK_DIR" \
  "platform-tools" "platforms;android-35" "build-tools;35.0.0"

echo "$LOG_PREFIX готово"
du -sh "$JDK_DIR" "$SDK_DIR"
