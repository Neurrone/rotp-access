@echo off
rem ROTP Access: install the mod into this game folder, or into the folder
rem given as the first argument (you can also drop the game folder onto this file).
setlocal
set "SCRIPT=%~dp0mods\rotp-access\deploy.ps1"
if not exist "%SCRIPT%" (
    echo ROTP Access: %SCRIPT% is missing. Extract the whole release zip, keeping its folders.
    pause
    exit /b 1
)
if "%~1"=="" (
    powershell -NoProfile -ExecutionPolicy Bypass -File "%SCRIPT%"
) else (
    powershell -NoProfile -ExecutionPolicy Bypass -File "%SCRIPT%" -GameDir "%~1"
)
if errorlevel 1 (
    echo.
    echo ROTP Access was NOT installed. The reason is above.
) else (
    echo.
    echo ROTP Access is installed. Start the game as usual.
)
pause
