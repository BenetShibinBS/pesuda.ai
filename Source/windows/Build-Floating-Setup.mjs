import fs from 'node:fs';
import path from 'node:path';
import os from 'node:os';
import crypto from 'node:crypto';
import {execFileSync} from 'node:child_process';
import {fileURLToPath} from 'node:url';
const directory = path.dirname(fileURLToPath(import.meta.url));
if (process.platform !== 'win32') throw new Error('Build this installer on Windows.');
const compiler = path.join(process.env.WINDIR || 'C:\\Windows', 'Microsoft.NET', 'Framework64', 'v4.0.30319', 'csc.exe');
const prefix = path.resolve(os.tmpdir(), 'FlowTypeSetupBuild-');
const scratch = fs.mkdtempSync(prefix);
try {
  let source = fs.readFileSync(path.join(directory, 'FloatingSetup.cs'), 'utf8');
  for (const [marker, name] of [['__EXE_HASH__','FlowType.exe'],['__SOURCE_HASH__','FlowType.cs']]) source = source.replace(marker, crypto.createHash('sha256').update(fs.readFileSync(path.join(directory,name))).digest('hex'));
  const generated = path.join(scratch, 'FloatingSetup.generated.cs'); fs.writeFileSync(generated, source);
  const output = path.join(directory, 'FlowType-Floating-Setup.exe');
  execFileSync(compiler, ['/nologo','/target:winexe','/out:'+output,'/win32manifest:'+path.join(directory,'app.manifest'),'/win32icon:'+path.join(directory,'FlowType.ico'),'/r:System.dll','/r:System.Core.dll','/r:System.Drawing.dll','/r:System.Windows.Forms.dll','/r:System.Security.dll','/resource:'+path.join(directory,'FlowType.exe')+',FlowTypePayload','/resource:'+path.join(directory,'FlowType.cs')+',FlowTypeSource',generated], {stdio:'inherit',windowsHide:true});
  execFileSync(output, ['--self-test'], {stdio:'inherit',windowsHide:true,timeout:30000});
  console.log('Floating installer built and checked.');
} finally {
  const resolved = path.resolve(scratch);
  if (!resolved.startsWith(prefix) || resolved.length <= prefix.length) throw new Error('Unexpected build cleanup path.');
  fs.rmSync(resolved,{recursive:true,force:true});
}
