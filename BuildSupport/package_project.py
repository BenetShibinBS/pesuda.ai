from pathlib import Path
import hashlib
import json
import xml.etree.ElementTree as ET
import zipfile

root = Path(__file__).resolve().parent.parent
project = root / 'Source'
for path in project.rglob('*.xml'):
    ET.parse(path)
ET.parse(project / 'windows' / 'FlowType.csproj')
ET.parse(project / 'windows' / 'app.manifest')
json.loads((project / 'backend' / 'package.json').read_text())

exe = project / 'windows' / 'FlowType.exe'
assert exe.read_bytes()[:2] == b'MZ'
digest = hashlib.sha256(exe.read_bytes()).hexdigest()
(project / 'windows' / 'FlowType.exe.sha256').write_text(digest + '  FlowType.exe\n', encoding='ascii')
archive = root / 'Releases' / 'FlowType-Windows-Android-MVP.zip'
paths = [p for p in project.rglob('*') if p.is_file()]
assert not any(p.name in ('.env', 'LOCAL_TOKEN.txt') for p in paths), 'Private credentials must not be delivered'
with zipfile.ZipFile(archive, 'w', zipfile.ZIP_DEFLATED) as output:
    for path in sorted(paths):
        if any(part in ('node_modules', '.gradle', 'build') for part in path.relative_to(project).parts):
            continue
        output.write(path, 'FlowType/' + path.relative_to(project).as_posix())
with zipfile.ZipFile(archive) as output:
    assert output.testzip() is None
    names = output.namelist()
    assert 'FlowType/windows/FlowType.exe' in names
    assert 'FlowType/android/app/src/main/java/com/flowtype/app/VoiceImeService.kt' in names
    assert not any(n.endswith('/.env') for n in names)
print(f'Packaged {len(names)} files; {archive.stat().st_size:,} bytes. XML, JSON, executable header and ZIP integrity checks passed.')
