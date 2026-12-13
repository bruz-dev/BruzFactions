@echo off
setlocal
cd /d "%~dp0\.."
set "OUT=%TEMP%\bruz-core-%RANDOM%-%RANDOM%"
mkdir "%OUT%"
javac --release 21 -d "%OUT%" src\main\java\com\bruz\factions\core\State.java src\test\java\com\bruz\factions\core\CoreTest.java
if errorlevel 1 (rmdir /s /q "%OUT%" & exit /b 1)
java -cp "%OUT%" com.bruz.factions.core.CoreTest
set "RESULT=%ERRORLEVEL%"
rmdir /s /q "%OUT%"
exit /b %RESULT%
