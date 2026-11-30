#!/usr/bin/env sh

export JAVA_HOME="/usr/lib/jvm/default-jvm"
export ANDROID_HOME="$HOME/android-sdk"
export PATH="$JAVA_HOME/bin:$ANDROID_HOME/cmdline-tools/bin:$ANDROID_HOME/platform-tools:$PATH"

GRADLE_USER_HOME=${GRADLE_USER_HOME:-$HOME/.gradle}
exec /usr/bin/gradle -p "$PWD" "$@"
