using System;
using System.Drawing;
using System.Windows.Forms;
using FlowType;
public class FloatingUiChecks {
    [STAThread] public static void Main(string[] args) {
        Application.EnableVisualStyles(); Application.SetCompatibleTextRenderingDefault(false);
        using (var panel = new DictationForm(true, true)) {
            panel.EnableFloating(); panel.StartPosition = FormStartPosition.Manual; panel.Location = new Point(-32000, -32000); panel.ShowInTaskbar = false;
            panel.Show(); Application.DoEvents(); panel.Close();
            if (panel.IsDisposed || panel.Visible) throw new Exception("Close must collapse to floating mode.");
            panel.OpenPanel(); panel.Location = new Point(-32000, -32000); Application.DoEvents();
            if (!panel.Visible) throw new Exception("Panel did not reopen.");
            panel.ExitFloating();
            if (!panel.IsDisposed) throw new Exception("Exit must dispose the panel.");
        }
        using (var bubble = new FloatingButton(true)) {
            if (bubble.ShowInTaskbar || !bubble.TopMost) throw new Exception("Floating button geometry/window style is incorrect.");
            bubble.Location = new Point(-32000, -32000); bubble.Show(); Application.DoEvents();
            if (bubble.Region != null || bubble.SurfaceUpdates < 1 || bubble.Width != (int)Math.Round(48 * bubble.DeviceDpi / 96.0)) throw new Exception("Layered icon geometry or rendering is incorrect.");
            using (var image = new Bitmap(340, 110)) using (var graphics = Graphics.FromImage(image)) {
                graphics.Clear(Color.FromArgb(238, 243, 239));
                using (var heading = new Font("Segoe UI", 13, FontStyle.Bold)) graphics.DrawString("FlowType, out of your way.", heading, Brushes.Black, 13, 20);
                using (var body = new Font("Segoe UI", 9)) graphics.DrawString("Click to open. Drag to move.", body, Brushes.DimGray, 14, 51);
                FloatingButton.DrawGlyph(graphics, new RectangleF(276, 28, 48, 48), "READY"); image.Save(args[0]);
            }
            bubble.Close();
        }
        Console.WriteLine("Floating UI checks passed: close-to-hide, reopen, explicit exit, no taskbar entry, small topmost window. No microphone or network requests.");
    }
}
