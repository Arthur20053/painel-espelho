@echo off
chcp 65001 >nul
rem Uso:  conectar_wifi.bat IP[:porta]     Ex.: conectar_wifi.bat 192.168.43.1:5555
rem Sem argumento, pergunta o IP. Porta padrao: 5555.
where adb >nul 2>nul
if errorlevel 1 (
  echo ERRO: o comando "adb" nao foi encontrado. Veja o LEIA-ME.md.
  pause & exit /b 1
)
set ALVO=%~1
if "%ALVO%"=="" set /p ALVO=Digite o IP do carro ^(ex.: 192.168.43.1 ou 192.168.43.1:5555^):
echo %ALVO% | findstr ":" >nul
if errorlevel 1 set ALVO=%ALVO%:5555
echo.
echo Conectando em %ALVO% ...
adb connect %ALVO%
echo.
adb devices
echo.
echo Deve aparecer "%ALVO%   device". Se aparecer "unauthorized", toque em Permitir na tela da central.
pause
