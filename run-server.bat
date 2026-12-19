@echo off
chcp 65001 > nul
echo [*] Kiem tra thu muc bin/...
if not exist "bin\server\HttpServer.class" (
    echo [!] Chua bien dich. Dang tu dong bien dich truoc...
    if not exist "bin" mkdir bin
    javac -encoding UTF-8 -cp "lib\*;." -d bin src\server\*.java src\client\*.java
)

echo [*] Dang khoi dong Web Server tren cong 8080...
echo [TIP] Mo trinh duyet truy cap: http://localhost:8080
java -cp "bin;lib\*" server.HttpServer 0.0.0.0 8080 www
pause
