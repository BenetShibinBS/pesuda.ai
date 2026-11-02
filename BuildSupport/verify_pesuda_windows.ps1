param([string]$ScreenshotDirectory = '')
$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path $PSScriptRoot -Parent
$taskFolder = Join-Path $projectRoot 'Tools/PesudaValidation/windows'
$screenshots = if ($ScreenshotDirectory) { [System.IO.Path]::GetFullPath($ScreenshotDirectory) } else { Join-Path $projectRoot 'Reports/PESUDA-Branding' }
New-Item -ItemType Directory -Force -Path $taskFolder, $screenshots | Out-Null
$framework = Join-Path $env:WINDIR 'Microsoft.NET/Framework64/v4.0.30319'
if (!(Test-Path "$framework/csc.exe")) { $framework = Join-Path $env:WINDIR 'Microsoft.NET/Framework/v4.0.30319' }
& "$projectRoot/Source/windows/Build.cmd"
if ($LASTEXITCODE -ne 0) { throw 'Windows application build failed.' }
$app = Join-Path $projectRoot 'Source/windows/FlowType.exe'
Copy-Item -LiteralPath $app -Destination $taskFolder
Copy-Item -LiteralPath "$app.config" -Destination $taskFolder
$references = @('/r:System.dll', '/r:System.Core.dll', '/r:System.Drawing.dll', '/r:System.Windows.Forms.dll', '/r:System.Runtime.Serialization.dll', '/r:System.Security.dll', "/r:$app", "/r:$framework/System.Net.Http.dll", "/r:$framework/WPF/WindowsBase.dll", "/r:$framework/WPF/UIAutomationClient.dll", "/r:$framework/WPF/UIAutomationTypes.dll")
$checks = @{
    CoreTests = "$projectRoot/Source/windows/CoreTests.cs"
    CloudAuthChecks = "$PSScriptRoot/CloudAuthChecks.cs"
    CloudLoopbackChecks = "$PSScriptRoot/CloudLoopbackChecks.cs"
    WindowLifecycleChecks = "$PSScriptRoot/WindowLifecycleChecks.cs"
    FloatingUiChecks = "$PSScriptRoot/FloatingUiChecks.cs"
    PremiumIconChecks = "$PSScriptRoot/PremiumIconChecks.cs"
    RenderWindows = "$PSScriptRoot/RenderWindows.cs"
    LiveWindowChecks = "$PSScriptRoot/LiveWindowChecks.cs"
}
foreach ($name in @('CoreTests', 'CloudAuthChecks', 'CloudLoopbackChecks', 'WindowLifecycleChecks', 'FloatingUiChecks', 'PremiumIconChecks', 'RenderWindows', 'LiveWindowChecks')) {
    $executable = Join-Path $taskFolder "$name.exe"
    $sourceFile = [System.IO.Path]::GetFullPath($checks[$name])
    & "$framework/csc.exe" /nologo /target:exe "/out:$executable" @references $sourceFile
    if ($LASTEXITCODE -ne 0) { throw "Compilation failed: $name" }
    $arguments = @(switch ($name) {
        'FloatingUiChecks' { @("$screenshots/windows-floating.png") }
        'PremiumIconChecks' { @("$screenshots/windows-alpha.png", "$screenshots/windows-icon-scales.png") }
        'RenderWindows' { @("$screenshots/windows-dark.png", "$screenshots/windows-minimum.png", "$screenshots/windows-light.png") }
        default { @() }
    })
    & $executable @arguments
    if ($LASTEXITCODE -ne 0) { throw "Verification failed: $name" }
}
Write-Output 'Windows build and all eight verification helpers passed.'
