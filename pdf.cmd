@echo off
rem Converts an HTML document to PDF in one step. Run "pdf" with no arguments for usage.
rem The logic lives in scripts\pdf.ps1; ExecutionPolicy Bypass applies to this one script only.
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0scripts\pdf.ps1" %*
exit /b %ERRORLEVEL%
