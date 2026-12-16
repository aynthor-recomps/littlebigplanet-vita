@echo off
rem Double-click on Windows: asks for the folder with your files and where to play (this PC, the Thor or both), then convert.py makes the game.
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
echo.
echo Where will you play?
echo   1 = on this PC
echo   2 = on the AYN Thor
echo   3 = both
choice /c 123 /n /m "Press 1, 2 or 3: "
set "T=pc"
if errorlevel 2 set "T=thor"
if errorlevel 3 set "T=both"
"..\python\python.exe" -X utf8 convert.py "%F%" --for %T%
echo.
pause
