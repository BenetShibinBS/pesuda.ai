using System.IO;
using FlowType;
public class GenerateFloatingIcon {
    public static void Main(string[] args) { using (var icon = FloatingButton.MakeTrayIcon()) using (var output = File.Create(args[0])) icon.Save(output); }
}
