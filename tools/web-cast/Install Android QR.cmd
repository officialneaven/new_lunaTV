@echo off
cd /d "%~dp0"
node install-qr.mjs
if errorlevel 1 pause
