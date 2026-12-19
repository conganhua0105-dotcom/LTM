@echo off
chcp 65001 > nul
echo ========================================================
echo         KHOI DONG HTTP CLIENT (TCP SOCKET)
echo ========================================================

if not exist "bin\client\HttpClientApp.class" (
    echo [*] Chua bien dich. Dang bien dich ma nguon...
    if not exist "bin" mkdir bin
    javac -encoding UTF-8 -d bin src\server\*.java src\client\*.java
)

set SERVER_IP=%1
if "%SERVER_IP%"=="" (
    set /p SERVER_IP="[?] Nhap dia chi IP Server (Vi du 192.168.137.1 hoac Enter de mac dinh localhost): "
)
if "%SERVER_IP%"=="" set SERVER_IP=localhost

set SERVER_PORT=%2
if "%SERVER_PORT%"=="" set SERVER_PORT=8080

echo [*] Dang ket noi toi HTTP Server tai %SERVER_IP%:%SERVER_PORT% ...
java -cp bin client.HttpClientApp %SERVER_IP% %SERVER_PORT%
pause
