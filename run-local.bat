@echo off
setlocal
cd /d "%~dp0"

echo [1/3] PostgreSQL
sc query postgresql-x64-16 | findstr /C:"RUNNING" >nul
if %errorlevel%==0 (
    echo       already running.
) else (
    net start postgresql-x64-16
    if errorlevel 1 (
        echo       FAILED - run this script as Administrator.
        pause
        exit /b 1
    )
)

echo [2/3] Redis
if not exist "tools\redis\redis-server.exe" (
    echo       missing tools\redis\redis-server.exe
    pause
    exit /b 1
)
start "wordgame-redis" /min /D "%~dp0tools\redis" "tools\redis\redis-server.exe"
timeout /t 2 /nobreak >nul

echo [3/3] Spring Boot backend
if not exist "target\wordgame-backend.jar" (
    echo       missing target\wordgame-backend.jar - build it first with: mvn package -DskipTests
    pause
    exit /b 1
)
if not exist "logs" mkdir "logs"
start "wordgame-backend" /min cmd /c "java -jar target\wordgame-backend.jar > logs\backend.log 2>&1"

echo Waiting for backend to come up...
set /a tries=0
:waitloop
timeout /t 2 /nobreak >nul
curl -s -o nul http://localhost:8080/api/v1/auth/login
if %errorlevel%==0 goto up
set /a tries+=1
if %tries% lss 15 goto waitloop
echo Backend did not respond within 30s - check logs\backend.log
pause
exit /b 1

:up
echo.
echo All services are up:
echo   Postgres : localhost:5432  ^(service postgresql-x64-16^)
echo   Redis    : localhost:6379  ^(window: wordgame-redis^)
echo   Backend  : http://localhost:8080  ^(window: wordgame-backend, log: logs\backend.log^)
echo Now run the mobile app manually:  cd mobile ^&^& npx expo start
pause
