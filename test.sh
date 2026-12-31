#!/bin/sh
# Compiles and tests the core with the compiler and JUnit shipped inside Gradle.
set -e
LIB=${GRADLE_HOME:-/opt/gradle}/lib
OUT=$(mktemp -d)
join() { ls "$@" | tr '\n' ':'; }
DEPS=$(join $LIB/kotlin-stdlib-2*.jar $LIB/junit-*.jar $LIB/hamcrest-core-*.jar)
COMPILER=$(join $LIB/kotlin-*.jar $LIB/kotlinx-coroutines-*.jar $LIB/trove4j*.jar $LIB/annotations-*.jar)
java -cp "$COMPILER" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -classpath "$DEPS" -d "$OUT" core/src
java -cp "$OUT:$DEPS" org.junit.runner.JUnitCore app.onyx.plugin.PluginTest
