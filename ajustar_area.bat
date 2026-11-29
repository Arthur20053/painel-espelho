@echo off
chcp 65001 >nul
rem Uso:  ajustar_area.bat [display_id] [x] [y] [largura] [altura]   (valores de x,y,largura,altura em % do painel)
rem Ex.:  ajustar_area.bat 2 20 15 60 70
set PKG=com.espelho.painel
if "%~1"=="" (
  echo Uso: ajustar_area.bat display_id x y largura altura
  echo Ex.:  ajustar_area.bat 2 20 15 60 70
  echo Use display_id -1 para automatico.
  exit /b 1
)
adb shell am start -n %PKG%/.MainActivity --ei display_id %1 --ei x %2 --ei y %3 --ei w %4 --ei h %5
