from pathlib import Path
import json, os, re, shutil, subprocess, sys
root = Path(__file__).resolve().parent.parent
tools = root / 'Tools/fa'
project = tools / 'project'
source = root / 'Source/android'
shutil.copytree(source, project, dirs_exist_ok=True, ignore=shutil.ignore_patterns('build','.gradle','.kotlin','local.properties','FlowType-Android.apk','FlowType-Android.apk.sha256'))
environment = os.environ.copy()
environment.update(json.loads((tools / 'environment.json').read_text(encoding='utf-8')))
(tools / 'tmp').mkdir(exist_ok=True)
environment['JAVA_TOOL_OPTIONS'] += ' -Djava.io.tmpdir=' + str(tools / 'tmp') + ' -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -XX:ReservedCodeCacheSize=96m -Xss512k'
low_memory = tools / 'low-memory.gradle'
low_memory.write_text("allprojects { tasks.withType(org.gradle.api.tasks.testing.Test).configureEach { maxHeapSize = '384m'; maxParallelForks = 1 } }\n", encoding='utf-8')
gradle = Path('C:/Users/benet/.gradle/wrapper/dists/gradle-8.12-all/ejduaidbjup3bmmkhw3rie4zb/gradle-8.12/bin/gradle.bat')
print('Compiling Android APK with Gradle 8.12 and Java 17.', flush=True)
resolve_only = '--resolve-dependencies' in sys.argv
tasks = ['compileDebugKotlin'] if resolve_only else ['assembleDebug','testDebugUnitTest','lintDebug']
subprocess.run([str(gradle),*([] if resolve_only or '--online' in sys.argv else ['--offline']),'--no-daemon','--console=plain','--max-workers=1','-I',str(low_memory),'-Dorg.gradle.jvmargs=-Xmx640m -XX:MaxMetaspaceSize=384m -Dfile.encoding=UTF-8','-Dorg.gradle.vfs.watch=false','-Pkotlin.compiler.execution.strategy=in-process','-Pkotlin.incremental=false',*tasks], cwd=project, env=environment, check=True)
if resolve_only: sys.exit(0)
apk = project / 'app/build/outputs/apk/debug/app-debug.apk'
assert apk.exists()
version = re.search(r'versionName\s*=\s*"([^"]+)"', (source / 'app/build.gradle.kts').read_text(encoding='utf-8')).group(1)
destination = root / ('Releases/FlowType-Android-' + version + '.apk')
shutil.copyfile(apk, destination)
print(f'Built APK: {destination.name}, {destination.stat().st_size:,} bytes', flush=True)
