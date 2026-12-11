@echo off
rem Double-click on Windows: asks for the folder with your files, then convert.py makes the game from it.
setlocal
cd /d "%~dp0"
if not exist "..\python\python.exe" (
  echo Unzip the whole download first, then open this again.
  pause
  exit /b 1
)
set "F=%~1"
if not defined F for /f "usebackq delims=" %%i in (`powershell -NoProfile -STA -Command "[Console]::OutputEncoding=[Text.Encoding]::UTF8; Add-Type -AssemblyName System.Windows.Forms; $d=New-Object System.Windows.Forms.FolderBrowserDialog; $d.Description='Choose the folder with your game, its update, the licence and the firmware'; if($d.ShowDialog() -eq 'OK'){$d.SelectedPath}"`) do set "F=%%i"
if not defined F exit /b 0
"..\python\python.exe" -X utf8 convert.py "%F%"
echo.
pause
