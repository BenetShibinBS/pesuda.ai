using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.Drawing;
using System.IO;
using System.Reflection;
using System.Runtime.InteropServices;
using System.Security.Cryptography;
using System.Threading.Tasks;
using System.Windows.Forms;

namespace FlowTypeSetup {
    public static class SetupEntry {
        [STAThread] public static int Main(string[] args) {
            if (args.Length > 0 && args[0] == "--self-test") {
                try { Package.SelfTest(); return 0; } catch (Exception error) { Console.Error.WriteLine(error.ToString()); return 1; }
            }
            Application.EnableVisualStyles(); Application.SetCompatibleTextRenderingDefault(false);
            Application.Run(new SetupForm()); return 0;
        }
    }
    public static class Package {
        // Replaced by the packaging script with checksums of the embedded source and executable.
        const string ExeHash = "__EXE_HASH__", SourceHash = "__SOURCE_HASH__", BrandHash = "__BRAND_HASH__", IconHash = "__ICON_HASH__", BuildHash = "__BUILD_HASH__", ConfigHash = "__CONFIG_HASH__";
        static byte[] Read(string resource, string expected) {
            using (var stream = Assembly.GetExecutingAssembly().GetManifestResourceStream(resource))
            using (var output = new MemoryStream()) {
                if (stream == null) throw new InvalidOperationException("The installer package is incomplete.");
                stream.CopyTo(output); byte[] data = output.ToArray();
                using (var sha = SHA256.Create()) { if (BitConverter.ToString(sha.ComputeHash(data)).Replace("-", "").ToLowerInvariant() != expected) throw new InvalidOperationException("The installer package could not be verified."); }
                return data;
            }
        }
        public static bool IsInstallation(string directory) {
            return Directory.Exists(Path.Combine(directory, "windows")) && File.Exists(Path.Combine(directory, "backend", "src", "main.mjs")) && File.Exists(Path.Combine(directory, "backend", ".env"));
        }
        // The app is closed before writing. Backups and the in-memory rollback below
        // protect replacement on volumes that do not support atomic File.Replace.
        static void WritePayload(string path, byte[] data) { File.WriteAllBytes(path, data); }
        public static void Apply(string directory) {
            directory = Path.GetFullPath(directory);
            if (!IsInstallation(directory)) throw new InvalidOperationException("Choose the existing FlowType folder containing your backend and Windows app.");
            var payload = new Dictionary<string, byte[]> {
                { "FlowType.exe", Read("FlowTypePayload", ExeHash) },
                { "FlowType.cs", Read("FlowTypeSource", SourceHash) },
                { "FlowType-brand.png", Read("FlowTypeBrandAsset", BrandHash) },
                { "FlowType.ico", Read("FlowTypeIconAsset", IconHash) },
                { "Build.cmd", Read("FlowTypeBuildSource", BuildHash) },
                { "FlowType.exe.config", Read("FlowTypeConfig", ConfigHash) },
                { "App.config", Read("FlowTypeConfig", ConfigHash) }
            };
            if (payload["FlowType.exe"].Length < 2 || payload["FlowType.exe"][0] != 77 || payload["FlowType.exe"][1] != 90) throw new InvalidOperationException("The Windows application package is invalid.");
            var previous = new Dictionary<string, byte[]>();
            foreach (var item in payload) {
                string destination = Path.Combine(directory, "windows", item.Key);
                previous[item.Key] = File.Exists(destination) ? File.ReadAllBytes(destination) : null;
                string backup = destination + ".before-floating.bak";
                if (File.Exists(destination) && !File.Exists(backup)) File.Copy(destination, backup);
            }
            try { foreach (var item in payload) WritePayload(Path.Combine(directory, "windows", item.Key), item.Value); }
            catch {
                foreach (var item in previous) {
                    try { string destination = Path.Combine(directory, "windows", item.Key); if (item.Value == null) { if (File.Exists(destination)) File.Delete(destination); } else WritePayload(destination, item.Value); } catch { }
                }
                throw;
            }
        }
        public static void CloseInstalledApp(string executable) {
            executable = Path.GetFullPath(executable);
            foreach (var process in Process.GetProcessesByName("FlowType")) using (process) {
                string running;
                try { running = process.MainModule.FileName; } catch { throw new InvalidOperationException("Close FlowType from its floating button or tray menu, then try again."); }
                if (!String.Equals(Path.GetFullPath(running), executable, StringComparison.OrdinalIgnoreCase)) continue;
                uint message = RegisterWindowMessage("FlowType.ExitForUpdate.v1");
                EnumWindows(delegate(IntPtr window, IntPtr unused) { uint pid; GetWindowThreadProcessId(window, out pid); if (pid == process.Id) PostMessage(window, message, IntPtr.Zero, IntPtr.Zero); return true; }, IntPtr.Zero);
                if (process.WaitForExit(700)) continue;
                process.CloseMainWindow();
                if (!process.WaitForExit(5000)) throw new InvalidOperationException("Finish recording or processing, then right-click the floating button and choose Exit FlowType. Click Install again.");
            }
        }
        public static void SelfTest() {
            string prefix = Path.GetFullPath(Path.Combine(Path.GetTempPath(), "FlowTypeInstallerTest-"));
            string directory = prefix + Guid.NewGuid().ToString("N");
            Directory.CreateDirectory(Path.Combine(directory, "windows")); Directory.CreateDirectory(Path.Combine(directory, "backend", "src"));
            try {
                File.WriteAllText(Path.Combine(directory, "backend", "src", "main.mjs"), "// fixture");
                string environment = Path.Combine(directory, "backend", ".env"); File.WriteAllText(environment, "fixture-settings-preserved");
                string executable = Path.Combine(directory, "windows", "FlowType.exe"); File.WriteAllText(executable, "old-executable");
                Apply(directory); Apply(directory);
                if (File.ReadAllText(environment) != "fixture-settings-preserved" || File.ReadAllText(executable + ".before-floating.bak") != "old-executable") throw new Exception("Installer did not preserve settings or backup.");
                if (!System.Text.Encoding.UTF8.GetString(File.ReadAllBytes(Path.Combine(directory, "windows", "FlowType.cs"))).Contains("class FloatingContext")) throw new Exception("Floating source missing from package.");
                Console.WriteLine("Installer payload integrity, update and backup checks passed.");
            } finally {
                string resolved = Path.GetFullPath(directory);
                if (!resolved.StartsWith(prefix, StringComparison.OrdinalIgnoreCase) || resolved.Length <= prefix.Length) throw new Exception("Unexpected test cleanup path.");
                if (Directory.Exists(resolved)) Directory.Delete(resolved, true);
            }
        }
        delegate bool EnumWindow(IntPtr window, IntPtr parameter);
        [DllImport("user32.dll")] static extern bool EnumWindows(EnumWindow callback, IntPtr parameter);
        [DllImport("user32.dll")] static extern uint GetWindowThreadProcessId(IntPtr window, out uint process);
        [DllImport("user32.dll", CharSet=CharSet.Unicode)] static extern uint RegisterWindowMessage(string name);
        [DllImport("user32.dll")] static extern bool PostMessage(IntPtr window, uint message, IntPtr wParam, IntPtr lParam);
    }
    public sealed class SetupForm : Form {
        string directory = @"D:\FlowType-Windows-Android-MVP\FlowType";
        readonly Button install = new Button();
        readonly Label status = new Label();
        readonly ProgressBar progress = new ProgressBar();
        bool installing;
        public SetupForm() {
            Text = "FlowType - Cloud voice"; ClientSize = new Size(460, 295); FormBorderStyle = FormBorderStyle.FixedDialog;
            MaximizeBox = false; MinimizeBox = false; StartPosition = FormStartPosition.CenterScreen; Font = new Font("Segoe UI", 10); BackColor = Color.FromArgb(249, 246, 251);
            Controls.Add(new Label { Text = "Your voice. Connected.", Font = new Font("Segoe UI", 20, FontStyle.Bold), AutoSize = true, Location = new Point(23, 23) });
            Controls.Add(new Label { Text = "FlowType stays at the screen edge.\nClick to open, drag to move, right-click to exit.\n\nSign in with Google. No API key needed on this PC.", AutoSize = false, Size = new Size(412, 94), Location = new Point(27, 82), ForeColor = Color.FromArgb(103, 91, 118) });
            install.Text = "Install cloud voice"; install.Location = new Point(27, 182); install.Size = new Size(405, 43);
            install.FlatStyle = FlatStyle.Flat; install.FlatAppearance.BorderSize = 0; install.BackColor = Color.FromArgb(173, 70, 145); install.ForeColor = Color.White; install.Font = new Font("Segoe UI", 11, FontStyle.Bold); Controls.Add(install);
            progress.Location = new Point(27, 235); progress.Size = new Size(405, 5); progress.Visible = false; Controls.Add(progress);
            status.Text = "Finish any recording before installing."; status.Location = new Point(27, 249); status.Size = new Size(405, 34); status.Font = new Font("Segoe UI", 8); Controls.Add(status);
            install.Click += async delegate { await Install(); };
            FormClosing += delegate(object sender, FormClosingEventArgs e) { if (installing) e.Cancel = true; };
        }
        async Task Install() {
            if (!Package.IsInstallation(directory)) using (var folder = new FolderBrowserDialog { Description = "Select your existing FlowType folder (containing backend and windows).", ShowNewFolderButton = false }) {
                if (folder.ShowDialog(this) != DialogResult.OK) return; directory = folder.SelectedPath;
                if (!Package.IsInstallation(directory)) { MessageBox.Show(this, "Choose the FlowType folder containing backend and windows."); return; }
            }
            installing = true; install.Enabled = false; progress.Visible = true; progress.Style = ProgressBarStyle.Marquee; status.Text = "Installing cloud voice...";
            try {
                string executable = Path.Combine(directory, "windows", "FlowType.exe");
                await Task.Run(delegate { Package.CloseInstalledApp(executable); Package.Apply(directory); });
                Process.Start(new ProcessStartInfo(executable) { WorkingDirectory = Path.GetDirectoryName(executable), UseShellExecute = true });
                installing = false;
                MessageBox.Show(this, "FlowType is now a small floating button at the right edge. Click it to open, then choose Continue with Google. Right-click it and choose Exit FlowType to quit.", "FlowType is ready", MessageBoxButtons.OK, MessageBoxIcon.Information);
                Close();
            } catch (Exception error) {
                status.Text = "Update not completed. Your backend settings were preserved.";
                MessageBox.Show(this, error is InvalidOperationException ? error.Message : "Could not replace the app. Close FlowType and try Install again.", "FlowType update", MessageBoxButtons.OK, MessageBoxIcon.Information);
            } finally { installing = false; if (!IsDisposed) { install.Enabled = true; progress.Visible = false; } }
        }
    }
}
