using System;
using System.Drawing;
using System.Reflection;
using System.Windows.Forms;
using FlowType;
public class RenderWindows {
    static Control Field(DictationForm form, string name) { return (Control)typeof(DictationForm).GetField(name, BindingFlags.Instance | BindingFlags.NonPublic).GetValue(form); }
    static void Layout(Control control) { control.PerformLayout(); foreach (Control child in control.Controls) Layout(child); }
    [STAThread] public static void Main(string[] args) {
        Application.EnableVisualStyles(); Application.SetCompatibleTextRenderingDefault(false);
        if (!BrandMark.HasArtwork) throw new Exception("Supplied brand artwork missing from executable.");
        using (var form = new DictationForm(true, false)) {
            form.StartPosition = FormStartPosition.Manual; form.Location = new Point(-32000, -32000); form.ShowInTaskbar = false;
            form.Show(); Layout(form); Application.DoEvents();
            if (Field(form, "endpoint").Parent != null || Field(form, "token").Parent != null || Field(form, "style").Parent != null) throw new Exception("Connection controls must remain outside the main UI.");
            Field(form, "preview").Text = "Sir, which task should I start after I finish this one?";
            Field(form, "totalMetric").Text = "4.3s"; Field(form, "speechMetric").Text = "2.2s"; Field(form, "englishMetric").Text = "2.1s";
            Field(form, "status").Text = "Sample preview - timing values are illustrative.";
            Layout(form);
            if (Field(form, "preview").Height < 45 || Field(form, "record").Height < 30) throw new Exception("Readable editor and recording target must fit.");
            using (var bitmap = new Bitmap(form.Width, form.Height)) { form.DrawToBitmap(bitmap, new Rectangle(0, 0, bitmap.Width, bitmap.Height)); bitmap.Save(args[0]); }
            form.Size = form.MinimumSize; Layout(form);
            if (Field(form, "preview").Height < 40) throw new Exception("Minimum window clips the editor.");
            using (var bitmap = new Bitmap(form.Width, form.Height)) { form.DrawToBitmap(bitmap, new Rectangle(0, 0, bitmap.Width, bitmap.Height)); bitmap.Save(args[1]); }
            form.Close();
        }
        if (args.Length > 2) using (var form = new DictationForm(true, true)) {
            form.StartPosition = FormStartPosition.Manual; form.Location = new Point(-32000, -32000); form.ShowInTaskbar = false;
            form.Show(); Layout(form); Application.DoEvents();
            Field(form, "preview").Text = "Could you let me know which task I should start next?";
            Field(form, "totalMetric").Text = "4.3s"; Field(form, "speechMetric").Text = "2.2s"; Field(form, "englishMetric").Text = "2.1s";
            Field(form, "status").Text = "Sample preview - Windows light theme.";
            using (var bitmap = new Bitmap(form.Width, form.Height)) { form.DrawToBitmap(bitmap, new Rectangle(0, 0, bitmap.Width, bitmap.Height)); bitmap.Save(args[2]); }
            form.Close();
        }
        Console.WriteLine("Rendered Windows UI at default and minimum sizes. No recording, network request, clipboard or typing was used.");
    }
}
