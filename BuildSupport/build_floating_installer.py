from pathlib import Path
import hashlib
import subprocess

root = Path(__file__).resolve().parent.parent
project = root / 'Source/windows'
source = (project / 'FloatingSetup.cs').read_text(encoding='utf-8')
for marker, name in [('__EXE_HASH__', 'FlowType.exe'), ('__SOURCE_HASH__', 'FlowType.cs'), ('__BRAND_HASH__', 'FlowType-brand.png'), ('__ICON_HASH__', 'FlowType.ico'), ('__BUILD_HASH__', 'Build.cmd'), ('__CONFIG_HASH__', 'FlowType.exe.config')]:
    source = source.replace(marker, hashlib.sha256((project / name).read_bytes()).hexdigest())
generated = root / 'BuildSupport/FloatingSetup.generated.cs'
generated.write_text(source, encoding='utf-8')
compiler = Path('C:/Windows/Microsoft.NET/Framework64/v4.0.30319/csc.exe')
output = root / 'Releases/FlowType-Cloud-Setup.exe'
subprocess.run([str(compiler), '/nologo', '/target:winexe', '/out:' + str(output), '/win32manifest:' + str(project / 'app.manifest'), '/win32icon:' + str(project / 'FlowType.ico'), '/r:System.dll', '/r:System.Core.dll', '/r:System.Drawing.dll', '/r:System.Windows.Forms.dll', '/r:System.Security.dll', '/resource:' + str(project / 'FlowType.exe') + ',FlowTypePayload', '/resource:' + str(project / 'FlowType.cs') + ',FlowTypeSource', '/resource:' + str(project / 'FlowType-brand.png') + ',FlowTypeBrandAsset', '/resource:' + str(project / 'FlowType.ico') + ',FlowTypeIconAsset', '/resource:' + str(project / 'Build.cmd') + ',FlowTypeBuildSource', '/resource:' + str(project / 'FlowType.exe.config') + ',FlowTypeConfig', str(generated)], check=True)
result = subprocess.run([str(output), '--self-test'], capture_output=True, text=True, timeout=30)
if result.returncode:
    raise RuntimeError(result.stderr or 'Installer self-test failed')
print('Standalone Windows installer compiled. Embedded payload integrity, installation, backup and settings-preservation checks passed.')
