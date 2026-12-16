#!/bin/bash
# usage: run1.sh <file.java>
J=/tmp/jdk-17.0.8+7/bin
rm -rf /tmp/lvtest && mkdir -p /tmp/lvtest/src && cp "$1" /tmp/lvtest/src/Bench.java
$J/javac -encoding UTF-8 -d /tmp/lvtest /tmp/lvtest/src/Bench.java || exit 99
$J/java -cp /tmp/lvtest Bench
echo "exit=$?"
