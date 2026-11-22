#!/usr/bin/env bash
set -e
cd "$(dirname "$0")"
mkdir -p bin
find src -name "*.java" > sources.txt
javac -encoding UTF-8 -cp "lib/*" -d bin @sources.txt
java -cp "bin:lib/*" client.LoginApp
