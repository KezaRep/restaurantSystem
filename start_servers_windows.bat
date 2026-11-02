@echo off
set CP=bin;lib\mysql-connector-j.jar
start "Restaurant NODE-A" java -cp "%CP%" server.RmiRestaurantServer 1099 NODE-A
start "Restaurant NODE-B" java -cp "%CP%" server.RmiRestaurantServer 1100 NODE-B
