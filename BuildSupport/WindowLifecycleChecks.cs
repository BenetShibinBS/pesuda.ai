using System;
using System.Drawing;
using System.Reflection;
using System.Windows.Forms;
using FlowType;
public class WindowLifecycleChecks {
 [STAThread] public static int Main(string[] args) {
  try {
   Application.SetUnhandledExceptionMode(UnhandledExceptionMode.ThrowException);
   Application.EnableVisualStyles(); Application.SetCompatibleTextRenderingDefault(false);
   int recreations = 0;
   using (var form = new Form()) using (var editor = new ModernEditor()) {
    form.StartPosition=FormStartPosition.Manual;form.Location=new Point(-32000,-32000);form.ShowInTaskbar=false;form.ClientSize=new Size(340,260);
    editor.Multiline=true;editor.ScrollBars=ScrollBars.Vertical;editor.Font=new Font("Segoe UI",12);editor.Location=new Point(8,8);editor.Size=new Size(300,180);
    form.Controls.Add(editor);form.Show();Application.DoEvents();
    editor.HandleCreated+=delegate{recreations++;};IntPtr handle=editor.Handle;Console.WriteLine("Created stable editor handle; beginning 24 maximum-length text/size changes.");
    for(int i=0;i<24;i++){if(i%6==0)Console.WriteLine("Editor resize cycle "+i);
     editor.Text=i%2==0?new string('W',24000):"A short English result.";
     editor.Size=new Size(i%3==0?120:300,i%4==0?24:180);Application.DoEvents();
     if(editor.Handle!=handle){handle=editor.Handle;}
    }
   }
   Console.WriteLine("Text edits/resizes completed. Editor handle recreations: "+recreations);
   if(recreations!=0)throw new Exception("Editor recreates its native window during normal text edits/resizes.");
   for(int i=0;i<4;i++)using(var panel=new DictationForm(true,true)){
    panel.EnableFloating();panel.StartPosition=FormStartPosition.Manual;panel.Location=new Point(-32000,-32000);panel.ShowInTaskbar=false;
    IntPtr hidden=panel.Handle;
    var preview=(TextBox)typeof(DictationForm).GetField("preview",BindingFlags.Instance|BindingFlags.NonPublic).GetValue(panel);
    panel.Show();Application.DoEvents();
    for(int n=0;n<3;n++){preview.Text=n%2==0?new string('X',6000):"Short text.";panel.Size=n%2==0?panel.MinimumSize:new Size(520,680);Application.DoEvents();panel.Close();panel.OpenPanel();panel.Location=new Point(-32000,-32000);Application.DoEvents();}
    panel.ExitFloating();
   }
   Console.WriteLine("Hidden startup, long/short results, minimum resizing and reopen cycles passed. No microphone/network/clipboard.");return 0;
  } catch(Exception error){Console.WriteLine(error.ToString());return 1;}
 }
}
