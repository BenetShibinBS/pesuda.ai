from pathlib import Path
import argparse, json, os, re, shutil, subprocess, sys
parser = argparse.ArgumentParser()
parser.add_argument('--online', action='store_true')
parser.add_argument('--resolve-dependencies', action='store_true')
parser.add_argument('--output', help='Project-relative candidate APK path; preserves existing release files during feature validation.')
parser.add_argument('--install-candidate', action='store_true', help='Create a non-debuggable side-load candidate using the existing debug signing identity; does not change production source metadata.')
parser.add_argument('--candidate-version-code', type=int)
parser.add_argument('--candidate-version-name')
options = parser.parse_args()
root = Path(__file__).resolve().parent.parent
if options.install_candidate:
    if not options.output or not options.candidate_version_code or not options.candidate_version_name:
        parser.error('--install-candidate requires --output, --candidate-version-code and --candidate-version-name')
    if not 0 < options.candidate_version_code <= 2100000000 or not re.fullmatch(r'[A-Za-z0-9][A-Za-z0-9.\-]{0,63}', options.candidate_version_name):
        parser.error('Invalid candidate version metadata')
elif options.candidate_version_code is not None or options.candidate_version_name is not None:
    parser.error('Version overrides require --install-candidate')
tools = root / 'Tools/fa'
project = tools / 'project'
source = root / 'Source/android'
# Synchronize staged application sources so removed features cannot survive copytree.
staged_sources = (project / 'app/src').resolve()
if not staged_sources.is_relative_to(project.resolve()): raise ValueError('Unexpected staging source directory')
if staged_sources.exists():
    for staged_file in staged_sources.rglob('*'):
        if staged_file.is_file() and not (source / 'app/src' / staged_file.relative_to(staged_sources)).exists():
            if not staged_file.resolve().is_relative_to(staged_sources): raise ValueError('Staged source escapes project')
            staged_file.unlink()
shutil.copytree(source, project, dirs_exist_ok=True, ignore=shutil.ignore_patterns('build','.gradle','.kotlin','local.properties','FlowType-Android.apk','FlowType-Android.apk.sha256'))
if options.install_candidate:
    staged_build = project / 'app/build.gradle.kts'
    content = staged_build.read_text(encoding='utf-8')
    source_code = int(re.search(r'versionCode\s*=\s*(\d+)', content).group(1))
    if options.candidate_version_code <= source_code: parser.error('Candidate version code must exceed the unchanged production version code')
    content, codes = re.subn(r'versionCode\s*=\s*\d+', 'versionCode = ' + str(options.candidate_version_code), content)
    content, names = re.subn(r'versionName\s*=\s*"[^"]+"', 'versionName = "' + options.candidate_version_name + '"', content)
    content, debug_blocks = re.subn(r'getByName\("debug"\)\s*\{', 'getByName("debug") { isDebuggable = false;', content)
    if (codes, names, debug_blocks) != (1, 1, 1): raise ValueError('Unexpected staging build structure; no install candidate produced')
    staged_build.write_text(content, encoding='utf-8')
    print('Install candidate: non-debuggable, same signing configuration, version ' + options.candidate_version_name + ' / code ' + str(options.candidate_version_code), flush=True)
environment = os.environ.copy()
environment.update(json.loads((tools / 'environment.json').read_text(encoding='utf-8')))
(tools / 'tmp').mkdir(exist_ok=True)
environment['JAVA_TOOL_OPTIONS'] += ' -Djava.io.tmpdir=' + str(tools / 'tmp') + ' -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -XX:ReservedCodeCacheSize=96m -Xss512k'
low_memory = tools / 'low-memory.gradle'
low_memory.write_text("allprojects { tasks.withType(org.gradle.api.tasks.testing.Test).configureEach { maxHeapSize = '384m'; maxParallelForks = 1 } }\n", encoding='utf-8')
gradle = Path('C:/Users/benet/.gradle/wrapper/dists/gradle-8.12-all/ejduaidbjup3bmmkhw3rie4zb/gradle-8.12/bin/gradle.bat')
print('Compiling Android APK with Gradle 8.12 and Java 17.', flush=True)
resolve_only = options.resolve_dependencies
tasks = ['compileDebugKotlin'] if resolve_only else ['assembleDebug','testDebugUnitTest','lintDebug']
subprocess.run([str(gradle),*([] if resolve_only or options.online else ['--offline']),'--no-daemon','--console=plain','--max-workers=1','-I',str(low_memory),'-Dorg.gradle.jvmargs=-Xmx640m -XX:MaxMetaspaceSize=384m -Dfile.encoding=UTF-8','-Dorg.gradle.vfs.watch=false','-Pkotlin.compiler.execution.strategy=in-process','-Pkotlin.incremental=false',*(['-Pandroid.injected.testOnly=false'] if options.install_candidate else []),*tasks], cwd=project, env=environment, check=True)
if resolve_only: sys.exit(0)
apk = project / 'app/build/outputs/apk/debug/app-debug.apk'
assert apk.exists()
version = re.search(r'versionName\s*=\s*"([^"]+)"', (source / 'app/build.gradle.kts').read_text(encoding='utf-8')).group(1)
destination = (root / options.output).resolve() if options.output else root / ('Releases/FlowType-Android-' + version + '.apk')
if not destination.is_relative_to(root): raise ValueError('APK output must remain inside this project.')
destination.parent.mkdir(parents=True, exist_ok=True)
shutil.copyfile(apk, destination)
print(f'Built APK: {destination.name}, {destination.stat().st_size:,} bytes', flush=True)
