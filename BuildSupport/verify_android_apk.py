from pathlib import Path
import argparse, json, os, re, subprocess, sys, zipfile
parser = argparse.ArgumentParser()
parser.add_argument('apk', nargs='?')
parser.add_argument('--installable', action='store_true', help='Require a standalone APK without debuggable or test-only install flags.')
options = parser.parse_args()
root = Path(__file__).resolve().parent.parent
tools = root / 'Tools/fa'
version = re.search(r'versionName\s*=\s*"([^"]+)"', (root / 'Source/android/app/build.gradle.kts').read_text(encoding='utf-8')).group(1)
apk = Path(options.apk).resolve() if options.apk else root / ('Releases/FlowType-Android-' + version + '.apk')
if not apk.is_file(): raise FileNotFoundError('Build the current APK first: ' + str(apk))
environment = os.environ.copy(); environment.update(json.loads((tools / 'environment.json').read_text()))
build = tools / 'sdk/build-tools/35.0.0'
for args in [[str(build / 'apksigner.bat'),'verify','--verbose','--print-certs',str(apk)],[str(build / 'zipalign.exe'),'-c','-P','16','4',str(apk)]]:
    result = subprocess.run(args, env=environment, capture_output=True, text=True, timeout=60)
    print(result.stdout)
    if result.returncode: raise RuntimeError(result.stderr or 'APK verification failed')
result = subprocess.run([str(build / 'aapt.exe'),'dump','badging',str(apk)], env=environment, capture_output=True, text=True, timeout=60, check=True)
lines = [line for line in result.stdout.splitlines() if line.startswith(('package:','sdkVersion:','targetSdkVersion:','application-label:','launchable-activity:','uses-permission:'))]
print('\n'.join(lines))
if options.installable:
    assert 'application-debuggable' not in result.stdout, 'Install candidate must not be debuggable'
    manifest = subprocess.run([str(build / 'aapt.exe'),'dump','xmltree',str(apk),'AndroidManifest.xml'],env=environment,capture_output=True,text=True,timeout=60,check=True).stdout
    assert not re.search(r'android:testOnly[^\n]*0xffffffff', manifest), 'Test-only APK cannot be installed normally'
    assert not re.search(r'^    A: split=', manifest, re.MULTILINE), 'Install candidate must be a standalone APK'
    print('Verified standalone, non-debuggable, non-test-only installation package.')
assert "name='com.flowtype.app'" in result.stdout
assert "sdkVersion:'26'" in result.stdout
assert "targetSdkVersion:'35'" in result.stdout
with zipfile.ZipFile(apk) as archive:
    names = archive.namelist()
    assert 'AndroidManifest.xml' in names and 'resources.arsc' in names and 'classes.dex' in names
    assert archive.read('classes.dex').startswith(b'dex\n')
    assert not any(name.startswith('lib/') for name in names)
    assert not any(name.endswith(('.env','.keystore','.jks')) for name in names)
print('Verified signed, aligned, architecture-independent APK with Android 8+ manifest and compiled DEX. No private key/configuration files packaged.')
