#!/bin/sh
set -eu
root=$(mktemp -d)
# The SDK contains native declarations only. Exercise the same parser with desktop org.json.
sed 's/import org.json.me./import org.json./' src/app/mweiboberry/Note.java > "$root/Note.java"
"$BILI_JDK/bin/javac" -encoding UTF-8 -cp "$JSON_JAR" -d "$root" "$root/Note.java" tests/ReaderCheck.java
"$BILI_JDK/bin/java" -cp "$root:$JSON_JAR" app.mweiboberry.ReaderCheck "$@"
