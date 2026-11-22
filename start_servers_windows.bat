@echo off
cd /d "%~dp0"
if not exist bin mkdir bin
dir /s /b src\\*.java > sources.txt
javac -encoding UTF-8 -cp "lib/*" -d bin @sources.txt
if errorlevel 1 pause & exit /b 1
set CP=bin;lib/*
start "Restaurant NODE-A" java -cp "%CP%" server.RmiRestaurantServer 1099 NODE-A
start "Restaurant NODE-B" java -cp "%CP%" server.RmiRestaurantServer 1100 NODE-B
