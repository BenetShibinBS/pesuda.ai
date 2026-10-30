@echo off
cd /d "%~dp0backend"
where node >nul 2>nul
if errorlevel 1 (
  echo Install Node.js 22 or later, then try again.
  pause
  exit /b 1
)
if not exist .env node scripts\setup.mjs
if errorlevel 1 exit /b 1
echo In another terminal, run Create-Session.cmd to get a one-hour session token.
node --env-file=.env src\main.mjs
pause
