using System;
using System.Diagnostics;
using System.IO;
using FlowTypeSetup;
public static class ApplyCloudUpdate {
 public static int Main(string[] args){try{
  string root=@"D:\FlowType-Windows-Android-MVP\FlowType";string exe=Path.Combine(root,"windows","FlowType.exe");
  Package.CloseInstalledApp(exe);Package.Apply(root);
  Process.Start(new ProcessStartInfo(exe,"--cloud-sign-in"){WorkingDirectory=Path.GetDirectoryName(exe),UseShellExecute=true});
  Console.WriteLine("Installed Windows cloud voice update and opened FlowType. Local backend settings were preserved.");return 0;
 }catch(Exception e){Console.WriteLine("Update could not finish: "+(e is InvalidOperationException?e.Message:"Close FlowType and run the Cloud setup installer."));return 1;}}
}
