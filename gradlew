#!/bin/sh
# Gradle wrapper script for Nux Terminal
# Auto-generated for GitHub Actions builds

APP_HOME=$(cd "$(dirname "$0")" && pwd)
APP_NAME="Gradle"
APP_CLASSPATH=""

# Determine the Java command to use to start the JVM.
if [ -n "$JAVA_HOME" ] ; then
    JAVACMD="$JAVA_HOME/bin/java"
else
    JAVACMD="java"
fi

if [ ! -x "$JAVACMD" ] ; then
    echo "ERROR: JAVA_HOME is not set correctly." >&2
    exit 1
fi

# Suppress deprecation warnings
JAVA_OPTS="$JAVA_OPTS -Xmx2048m"

exec "$JAVACMD" \
    $JAVA_OPTS \
    -classpath "$APP_HOME/gradle/wrapper/gradle-wrapper.jar" \
    org.gradle.wrapper.GradleWrapperMain "$@"
