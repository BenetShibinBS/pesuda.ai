using System;
using System.Reflection;
using System.Threading;
using System.Windows.Forms;
using FlowType;

class LiveWindowChecks {
    static object Get(object target,string name){return target.GetType().GetField(name,BindingFlags.Instance|BindingFlags.NonPublic).GetValue(target);}
    static void Set(object target,string name,object value){target.GetType().GetField(name,BindingFlags.Instance|BindingFlags.NonPublic).SetValue(target,value);}
    static void Call(object target,string name){target.GetType().GetMethod(name,BindingFlags.Instance|BindingFlags.NonPublic).Invoke(target,null);}
    static void Check(bool value,string message){if(!value)throw new InvalidOperationException(message);}
    [STAThread] static int Main(){
        try{
            Application.EnableVisualStyles();
            using(var token=new CancellationTokenSource())using(var waiting=new LiveDictationClient(token.Token)){waiting.AddAudio(new byte[4800]);Check(!waiting.IsReady,"Audio should buffer before the model is ready.");var finish=waiting.Finish();Check(!finish.IsCompleted,"Stopping before connection must wait for readiness, not lose buffered audio.");waiting.Dispose();Check(finish.IsCanceled,"Cancellation must release a pending early Stop.");}
            using(var form=new DictationForm(true,true))using(var token=new CancellationTokenSource()){
                form.StartPosition=FormStartPosition.Manual;form.Location=new System.Drawing.Point(-32000,-32000);form.ShowInTaskbar=false;
                form.Show();Application.DoEvents();
                var preview=(TextBox)Get(form,"preview");var copy=(Button)Get(form,"copy");
                Set(form,"live",new LiveDictationClient(token.Token));Set(form,"recording",true);preview.ReadOnly=true;preview.Text="unfinished live speech";Call(form,"UpdateActions");Check(!copy.Enabled,"Provisional speech must not be copyable while recording.");
                Call(form,"CancelRecording");Check(preview.TextLength==0&&!copy.Enabled,"Cancelled live speech must be discarded and not copyable.");Check(!preview.ReadOnly,"Editor should be editable after cancellation.");
                Set(form,"live",new LiveDictationClient(token.Token));Set(form,"busy",true);((Button)Get(form,"record")).Enabled=false;Call(form,"CancelRecording");Check(Get(form,"live")==null&&!(bool)Get(form,"busy")&&((Button)Get(form,"record")).Enabled,"Cancelling a connecting session must reset it before the microphone starts.");
                var previous=new LiveDictationClient(token.Token);var current=new LiveDictationClient(token.Token);Set(form,"live",current);Set(form,"busy",true);preview.Text="new recording";form.GetType().GetMethod("FinishLiveUi",BindingFlags.Instance|BindingFlags.NonPublic).Invoke(form,new object[]{previous,false});Check(Get(form,"live")==current&&(bool)Get(form,"busy")&&preview.Text=="new recording","A stale session must not clear or cancel a newer recording.");Call(form,"CancelRecording");
                form.Close();Application.DoEvents();
            }
            Console.WriteLine("Live cancellation checks passed: provisional text cannot be copied, and cancellation clears it. No microphone, network or clipboard used.");return 0;
        }catch(Exception e){Console.WriteLine(e.GetBaseException().Message);return 1;}
    }
}
