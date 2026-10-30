from pathlib import Path
import concurrent.futures
import hashlib
import json
import os
import subprocess
import urllib.request
import zipfile
root = Path(__file__).resolve().parent.parent
cache = root / 'BuildSupport/android-tools'
cache.mkdir(parents=True, exist_ok=True)
tools = root / 'Tools/fa'
tools.mkdir(parents=True, exist_ok=True)
def fetch(url, destination):
    if destination.exists(): return
    print('Downloading ' + destination.name, flush=True)
    temporary = destination.with_suffix('.download')
    with urllib.request.urlopen(url, timeout=60) as response, temporary.open('wb') as output:
        while data := response.read(1024 * 1024): output.write(data)
    temporary.rename(destination)
    print('Downloaded ' + destination.name, flush=True)
def extract(source, destination):
    destination.mkdir(parents=True, exist_ok=True)
    with zipfile.ZipFile(source) as archive:
        target = destination.resolve()
        for item in archive.infolist():
            if not (target / item.filename).resolve().is_relative_to(target): raise RuntimeError('Unsafe archive path')
        archive.extractall(target)
jdk_zip = cache / 'microsoft-jdk-17.zip'
sdk_zip = cache / 'android-commandline-tools.zip'
with concurrent.futures.ThreadPoolExecutor(max_workers=2) as pool:
    jobs = [pool.submit(fetch, 'https://aka.ms/download-jdk/microsoft-jdk-17-windows-x64.zip', jdk_zip), pool.submit(fetch, 'https://dl.google.com/android/repository/commandlinetools-win-13114758_latest.zip', sdk_zip)]
    for job in jobs: job.result()
if hashlib.sha256(sdk_zip.read_bytes()).hexdigest() != '98b565cb657b012dae6794cefc0f66ae1efb4690c699b78a614b4a6a3505b003': raise RuntimeError('Android tools checksum mismatch')
expected_jdk = urllib.request.urlopen('https://aka.ms/download-jdk/microsoft-jdk-17.0.21.0.2-windows-x64.zip.sha256sum.txt',timeout=60).read().decode().split()[0].lower()
if hashlib.sha256(jdk_zip.read_bytes()).hexdigest() != expected_jdk: raise RuntimeError('JDK checksum mismatch')
extract(jdk_zip, tools / 'jdk')
sdk = tools / 'sdk'
extract(sdk_zip, sdk / 'cmdline-tools/latest')
sdkmanager = sdk / 'cmdline-tools/latest/cmdline-tools/bin/sdkmanager.bat'
jdk = next((tools / 'jdk').glob('jdk-*'))
environment = os.environ.copy()
environment.update(JAVA_HOME=str(jdk), ANDROID_HOME=str(sdk), ANDROID_SDK_ROOT=str(sdk), ANDROID_USER_HOME=str(tools / 'android-user'), GRADLE_USER_HOME=str(tools / 'gradle-home'), JAVA_TOOL_OPTIONS='-Duser.home=' + str(tools / 'java-home'))
environment['PATH'] = str(jdk / 'bin') + os.pathsep + environment.get('PATH', '')
for folder in ['android-user','java-home','gradle-home']: (tools / folder).mkdir(exist_ok=True)
(tools / 'environment.json').write_text(json.dumps({key:environment[key] for key in ['JAVA_HOME','ANDROID_HOME','ANDROID_SDK_ROOT','ANDROID_USER_HOME','GRADLE_USER_HOME','JAVA_TOOL_OPTIONS','PATH']}),encoding='utf-8')
print('Tools verified and extracted. Installing Android platform/build tools.',flush=True)
subprocess.run([str(sdkmanager),'--sdk_root='+str(sdk),'platforms;android-35','build-tools;35.0.0','platform-tools'], input='y\n'*20, text=True, env=environment, check=True)
print('Android build prerequisites are ready.',flush=True)
