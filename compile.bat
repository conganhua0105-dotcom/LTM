@echo off
chcp 65001 > nul
echo ========================================================
echo   BIEN DICH DU AN WEB SERVER HTTP (CLIENT-SERVER)
echo ========================================================

if not exist "bin" mkdir bin

echo [*] Dang bien dich ma nguon Java vao thu muc bin/...
javac -encoding UTF-8 -cp "lib\*;." -d bin src\server\*.java src\client\*.java

if %ERRORLEVEL% EQU 0 (
    echo [OK] Bien dich thanh cong! Tat ca file .class da san sang trong bin/
) else (
    echo [ERROR] Bien dich that bai. Vui long kiem tra lai loi tren man hinh.
)
pause
