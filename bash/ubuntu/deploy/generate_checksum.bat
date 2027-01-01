@echo off
powershell -ExecutionPolicy Bypass -File "%~dp0gen_checksum.ps1"
if errorlevel 1 pause