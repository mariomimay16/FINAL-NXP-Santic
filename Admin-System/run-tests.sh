#!/bin/sh
# Headless checks (no JavaFX needed): business rules, account layer, schema.
set -e
cd "$(dirname "$0")"; rm -rf out; mkdir out
SRC=$(find src -name '*.java' | grep -v '/ui/' | grep -v 'Demo.java')
javac -d out $SRC 2>/dev/null || java -m jdk.compiler/com.sun.tools.javac.Main -d out $SRC
cp -r src/main/resources/. out/
java -cp out sigma.CoreTests
java -cp out sigma.AccountTests
(cd db && python3 verify_schema.py | tail -1)
