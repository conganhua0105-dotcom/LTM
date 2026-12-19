@echo off
chcp 65001 > nul
echo [*] Dang kiem tra ma nguon va bien dich...
if not exist "bin" mkdir bin
javac -encoding UTF-8 -cp "lib\*;." -d bin src\server\*.java src\client\*.java

echo [*] Dang khoi dong Giao dien do hoa (GUI) HTTP Client...
start javaw -cp "bin;lib\*" client.HttpClientGui
exit
