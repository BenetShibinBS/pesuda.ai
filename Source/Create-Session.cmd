@echo off
cd /d "%~dp0backend"
if not exist .env node scripts\setup.mjs
if errorlevel 1 exit /b 1
echo This private session token expires in one hour. Paste it into FlowType settings.
node --env-file=.env scripts\token.mjs
pause
