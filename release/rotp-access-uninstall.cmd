@echo off
rem ROTP Access: remove the mod from this game folder, or from the folder given
rem as the first argument. Your mod settings are kept unless you add /all.
setlocal
set "SCRIPT=%~dp0mods\rotp-access\deploy.ps1"
if not exist "%SCRIPT%" (
    echo ROTP Access: %SCRIPT% is missing, so the mod is not installed here.
    pause
    exit /b 1
)
set "EXTRA="
if /i "%~1"=="/all" (
    set "EXTRA=-RemoveSettings"
    shift
)
if "%~1"=="" (
    powershell -NoProfile -ExecutionPolicy Bypass -File "%SCRIPT%" -Uninstall %EXTRA%
) else (
    powershell -NoProfile -ExecutionPolicy Bypass -File "%SCRIPT%" -Uninstall %EXTRA% -GameDir "%~1"
)
if errorlevel 1 (
    echo.
    echo ROTP Access was NOT uninstalled. The reason is above.
)
pause
