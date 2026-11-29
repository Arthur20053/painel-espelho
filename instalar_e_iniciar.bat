@echo off
chcp 65001 >nul
setlocal
set PKG=com.espelho.painel
set APK=app\build\outputs\apk\debug\app-debug.apk
rem Uso:  instalar_e_iniciar.bat [IP[:porta]] [caminho_do_apk]
rem Ex.:  instalar_e_iniciar.bat 192.168.43.1:5555
set ALVO=%~1
if not "%~2"=="" set APK=%~2

echo.
echo === 1/5  Verificando o ADB ===
where adb >nul 2>nul
if errorlevel 1 (
  echo ERRO: o comando "adb" nao foi encontrado. Veja o LEIA-ME.md, secao "Instalar o ADB".
  pause & exit /b 1
)

echo.
echo === 2/5  Conectando ao carro ===
adb start-server
if not "%ALVO%"=="" (
  echo %ALVO% | findstr ":" >nul
  if errorlevel 1 set ALVO=%ALVO%:5555
  adb connect %ALVO%
)
adb devices
echo.
echo Se aparecer "unauthorized", toque em PERMITIR na tela da central.
echo Se a lista estiver vazia, rode antes:  conectar_wifi.bat IP_DO_CARRO
echo.
pause

echo.
echo === 3/5  Instalando o app ===
if not exist "%APK%" (
  echo ERRO: APK nao encontrado em %APK%
  echo Gere o APK no Android Studio ^(Build ^> Build APK^) ou passe o caminho como 2o argumento.
  pause & exit /b 1
)
adb install -r "%APK%"
if errorlevel 1 (
  echo ERRO ao instalar. Tente: adb uninstall %PKG%  e rode de novo.
  pause & exit /b 1
)

echo.
echo === 4/5  Concedendo permissoes ===
adb shell appops set %PKG% SYSTEM_ALERT_WINDOW allow
adb shell appops set %PKG% PROJECT_MEDIA allow
adb shell pm grant %PKG% android.permission.POST_NOTIFICATIONS 2>nul

echo.
echo === 5/5  Abrindo o app ===
adb shell am start -n %PKG%/.MainActivity

echo.
echo Pronto. Se o painel nao mostrar a imagem, abra o app na central, escolha o display
echo na lista e toque em "Reaplicar". Logs:  adb logcat -s EspelhoPainel
pause
