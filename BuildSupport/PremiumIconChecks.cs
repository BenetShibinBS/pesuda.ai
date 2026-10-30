using System;
using System.Drawing;
using System.Drawing.Imaging;
using System.Runtime.InteropServices;
using System.Windows.Forms;
using FlowType;
public class PremiumIconChecks {
 [DllImport("user32.dll")] static extern int GetDpiForWindow(IntPtr h);
 [DllImport("user32.dll")] static extern IntPtr SendMessage(IntPtr h,int message,IntPtr wParam,IntPtr lParam);
 [DllImport("user32.dll")] static extern uint GetGuiResources(IntPtr process,int flag);
 [STAThread]public static int Main(string[]args){
  try{
   Application.EnableVisualStyles();Application.SetCompatibleTextRenderingDefault(false);Application.SetUnhandledExceptionMode(UnhandledExceptionMode.ThrowException);
   using(var bubble=new FloatingButton(true)){
    bubble.Location=new Point(-32000,-32000);bubble.Show();Application.DoEvents();
    if(bubble.Region!=null)throw new Exception("Hard window-region clipping must be removed.");
    if(bubble.SurfaceUpdates<1)throw new Exception("Native alpha upload did not run.");
    int updates=bubble.SurfaceUpdates;bubble.Hide();bubble.Show();Application.DoEvents();
    if(bubble.SurfaceUpdates<=updates)throw new Exception("Icon surface was not refreshed on reopen.");
    int dpi=GetDpiForWindow(bubble.Handle);Console.WriteLine("Native icon DPI="+dpi+" pixels="+bubble.ClientSize.Width+" alpha uploads="+bubble.SurfaceUpdates);
    if(dpi<96||bubble.ClientSize.Width<48)throw new Exception("Invalid DPI geometry.");
    int clicks=0;bubble.OpenRequested+=delegate{clicks++;};
    SendMessage(bubble.Handle,0x0201,new IntPtr(1),new IntPtr(24|(24<<16)));SendMessage(bubble.Handle,0x0202,IntPtr.Zero,new IntPtr(24|(24<<16)));
    if(clicks!=1)throw new Exception("Floating icon click did not reach its action.");
    IntPtr handle=bubble.Handle;uint before=GetGuiResources(System.Diagnostics.Process.GetCurrentProcess().Handle,0);
    for(int i=0;i<60;i++)bubble.SetState(i%2==0?"LISTENING":"READY");
    uint after=GetGuiResources(System.Diagnostics.Process.GetCurrentProcess().Handle,0);
    if(after>before+3)throw new Exception("Layered surface leaks GDI resources.");
    if(bubble.Handle!=handle)throw new Exception("Painting recreated the icon HWND.");
    using(var surface=bubble.RenderSurface()){
     if(surface.GetPixel(0,0).A!=0)throw new Exception("Icon corner must be transparent.");
     bool soft=false;for(int y=0;y<surface.Height;y++)for(int x=0;x<surface.Width;x++){int a=surface.GetPixel(x,y).A;if(a>0&&a<255)soft=true;}
     if(!soft)throw new Exception("Soft alpha edges are missing.");
     surface.Save(args[0]);
    }
    Console.WriteLine("60 native alpha redraws: stable HWND and bounded GDI resources ("+before+" -> "+after+").");bubble.Close();
   }
   using(var sheet=new Bitmap(480,268,PixelFormat.Format32bppArgb))using(var g=Graphics.FromImage(sheet)){
    g.Clear(Color.FromArgb(247,249,247));using(var font=new Font("Segoe UI",9)){
     int[]sizes={48,60,72,96};int[]scales={100,125,150,200};int x=18;
     for(int i=0;i<sizes.Length;i++){
      int n=sizes[i];FloatingButton.DrawGlyph(g,new RectangleF(x,22,n,n),"READY");
      using(var brush=new SolidBrush(Color.FromArgb(30,39,34)))g.FillRectangle(brush,x-3,152,n+6,104);
      FloatingButton.DrawGlyph(g,new RectangleF(x,156,n,n),"READY");
      g.DrawString(scales[i]+"% / "+n+"px",font,Brushes.DimGray,x,121);x+=n+32;
     }
    }sheet.Save(args[1]);
   }
   Console.WriteLine("Transparent edges and 48/60/72/96px light/dark icon renders checked. No microphone/backend/input.");return 0;
  }catch(Exception e){Console.WriteLine(e.ToString());return 1;}
 }
}
