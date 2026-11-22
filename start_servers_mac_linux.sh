#!/usr/bin/env bash
set -e
cd "$(dirname "$0")"
mkdir -p bin
find src -name "*.java" > sources.txt
javac -encoding UTF-8 -cp "lib/*" -d bin @sources.txt
CP="bin:lib/*"
java -cp "$CP" server.RmiRestaurantServer 1099 NODE-A &
PID_A=$!
java -cp "$CP" server.RmiRestaurantServer 1100 NODE-B &
PID_B=$!
echo "RMI nodes started: NODE-A=$PID_A NODE-B=$PID_B"
wait
