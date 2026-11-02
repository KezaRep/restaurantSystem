#!/usr/bin/env bash
set -e
CP="bin:lib/mysql-connector-j.jar"
java -cp "$CP" server.RmiRestaurantServer 1099 NODE-A &
PID_A=$!
java -cp "$CP" server.RmiRestaurantServer 1100 NODE-B &
PID_B=$!
echo "RMI nodes started: NODE-A=$PID_A NODE-B=$PID_B"
wait
