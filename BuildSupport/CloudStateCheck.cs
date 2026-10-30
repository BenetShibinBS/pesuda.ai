using System;
using System.IO;
using FlowType;
public static class CloudStateCheck {
 public static void Main(){var a=CloudAuth.Load();Console.WriteLine("Cloud enabled: "+a.Enabled+"; signed in: "+CloudAuth.SignedIn+"; pending sign-in: "+(!String.IsNullOrEmpty(a.State))+"; pending callback: "+(!String.IsNullOrEmpty(a.Callback)));Console.WriteLine("Encrypted cloud store exists: "+File.Exists(Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),"FlowType","cloud.dat")));using(var key=Microsoft.Win32.Registry.CurrentUser.OpenSubKey(@"Software\Classes\com.flowtype.app\shell\open\command")){var route=key==null?"":key.GetValue("") as string;Console.WriteLine("Windows return link registered: "+(!String.IsNullOrEmpty(route)&&route.Contains("FlowType.exe")&&route.Contains("--cloud-callback")));}}
}
