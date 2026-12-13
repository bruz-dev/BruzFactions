@echo off
cd /d "%~dp0\.."
where gradle >nul 2>nul || (echo Install Gradle 9.2.1 and JDK 21 first. & exit /b 1)
call gradle clean build
exit /b %errorlevel%
