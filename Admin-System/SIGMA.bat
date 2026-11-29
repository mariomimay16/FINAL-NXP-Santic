@echo off
cd /d "%~dp0"
mvn -q compile org.openjfx:javafx-maven-plugin:0.0.8:run
if errorlevel 1 pause
