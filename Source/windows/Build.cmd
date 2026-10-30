@echo off
setlocal
cd /d "%~dp0"
set "FLOWTYPE_FRAMEWORK=%WINDIR%\Microsoft.NET\Framework64\v4.0.30319"
if not exist "%FLOWTYPE_FRAMEWORK%\csc.exe" set "FLOWTYPE_FRAMEWORK=%WINDIR%\Microsoft.NET\Framework\v4.0.30319"
if not exist "%FLOWTYPE_FRAMEWORK%\csc.exe" (
  echo Install .NET Framework 4.8 or Visual Studio Build Tools.
  exit /b 1
)
"%FLOWTYPE_FRAMEWORK%\csc.exe" /nologo /target:winexe /out:FlowType.exe /win32manifest:app.manifest /win32icon:FlowType.ico /r:System.dll /r:System.Core.dll /r:System.Drawing.dll /r:System.Windows.Forms.dll /r:System.Runtime.Serialization.dll /r:System.Security.dll /r:"%FLOWTYPE_FRAMEWORK%\System.Net.Http.dll" /r:"%FLOWTYPE_FRAMEWORK%\WPF\WindowsBase.dll" /r:"%FLOWTYPE_FRAMEWORK%\WPF\UIAutomationClient.dll" /r:"%FLOWTYPE_FRAMEWORK%\WPF\UIAutomationTypes.dll" /resource:FlowType-brand.png,FlowTypeBrand FlowType.cs
if errorlevel 1 exit /b %errorlevel%
copy /y App.config FlowType.exe.config >nul
exit /b %errorlevel%
