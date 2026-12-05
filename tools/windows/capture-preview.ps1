# Best-effort CI screenshot of the actual prototype window, not a visual test.
param(
    [Parameter(Mandatory=$true)][string]$Exe,
    [Parameter(Mandatory=$true)][string]$Psd,
    [Parameter(Mandatory=$true)][string]$Output
)
$ErrorActionPreference = 'Stop'
$proc = $null
$bitmap = $null
$graphics = $null
$stdout = $null
$stderr = $null
try {
    $Exe = (Resolve-Path -LiteralPath $Exe).Path
    $Psd = (Resolve-Path -LiteralPath $Psd).Path
    Add-Type -AssemblyName System.Drawing
    Add-Type -AssemblyName System.Windows.Forms
    Add-Type -TypeDefinition @'
using System;
using System.Runtime.InteropServices;
public static class VibeToonCaptureWindow {
    [StructLayout(LayoutKind.Sequential)] public struct RECT { public int Left, Top, Right, Bottom; }
    [DllImport("user32.dll", CharSet = CharSet.Unicode, SetLastError = true)] public static extern IntPtr FindWindowW(string cls, string title);
    [DllImport("user32.dll")] public static extern bool IsWindowVisible(IntPtr hwnd);
    [DllImport("user32.dll")] public static extern bool IsIconic(IntPtr hwnd);
    [DllImport("user32.dll")] public static extern bool GetWindowRect(IntPtr hwnd, out RECT rect);
    [DllImport("user32.dll")] public static extern bool SetForegroundWindow(IntPtr hwnd);
    [DllImport("user32.dll")] public static extern IntPtr GetForegroundWindow();
    [DllImport("user32.dll")] public static extern uint GetWindowThreadProcessId(IntPtr hwnd, out uint pid);
}
'@
    $stdout = Join-Path $env:RUNNER_TEMP 'preview-screenshot-stdout.txt'
    $stderr = Join-Path $env:RUNNER_TEMP 'preview-screenshot-stderr.txt'
    $proc = Start-Process -FilePath $Exe -WorkingDirectory (Split-Path -Parent $Exe) -ArgumentList @("`"--psd=$Psd`"") -RedirectStandardOutput $stdout -RedirectStandardError $stderr -PassThru
    $hwnd = [IntPtr]::Zero
    $decoded = $false
    Write-Host "Capture environment: userInteractive=$([Environment]::UserInteractive); session=$([System.Diagnostics.Process]::GetCurrentProcess().SessionId); virtualScreen=$([System.Windows.Forms.SystemInformation]::VirtualScreen)"
    for ($i = 0; $i -lt 30; $i++) {
        Start-Sleep -Seconds 1
        if ($proc.HasExited) { throw "Preview process exited: $($proc.ExitCode)" }
        $hwnd = [VibeToonCaptureWindow]::FindWindowW($null, 'VibeToon Windows renderer preview')
        $logs = @($stdout, $stderr) | Where-Object { Test-Path -LiteralPath $_ } | ForEach-Object { Get-Content -LiteralPath $_ -Raw }
        $decoded = [bool]($logs -match 'VT/Native: decode layer')
        if ($hwnd -ne [IntPtr]::Zero -and $decoded) { break }
    }
    Write-Host "Capture observations: windowFound=$($hwnd -ne [IntPtr]::Zero); decoderMessageSeen=$decoded"
    if ($hwnd -eq [IntPtr]::Zero -or !$decoded) { throw 'Required window and decoder evidence were not both observed within 30 seconds' }
    [uint32]$windowPid = 0
    [void][VibeToonCaptureWindow]::GetWindowThreadProcessId($hwnd, [ref]$windowPid)
    if ($windowPid -ne $proc.Id) { throw 'Preview title belongs to a different process; refusing capture' }
    if (![VibeToonCaptureWindow]::IsWindowVisible($hwnd) -or [VibeToonCaptureWindow]::IsIconic($hwnd)) { throw 'Preview window is hidden or minimized' }
    [void][VibeToonCaptureWindow]::SetForegroundWindow($hwnd)
    Start-Sleep -Seconds 2
    if ([VibeToonCaptureWindow]::GetForegroundWindow() -ne $hwnd) { throw 'Could not bring preview to foreground on the CI desktop' }
    $rect = New-Object VibeToonCaptureWindow+RECT
    if (![VibeToonCaptureWindow]::GetWindowRect($hwnd, [ref]$rect)) { throw 'GetWindowRect failed' }
    $w = $rect.Right - $rect.Left; $h = $rect.Bottom - $rect.Top
    $screen = [System.Windows.Forms.SystemInformation]::VirtualScreen
    if ($w -le 0 -or $h -le 0 -or $rect.Left -lt $screen.Left -or $rect.Top -lt $screen.Top -or $rect.Right -gt $screen.Right -or $rect.Bottom -gt $screen.Bottom) { throw 'Window is outside the visible desktop' }
    $bitmap = New-Object System.Drawing.Bitmap($w, $h)
    $graphics = [System.Drawing.Graphics]::FromImage($bitmap)
    $graphics.CopyFromScreen($rect.Left, $rect.Top, 0, 0, $bitmap.Size)
    # Reject a completely blank capture, common on locked/headless desktops.
    $colors = [System.Collections.Generic.HashSet[int]]::new()
    for ($y = 0; $y -lt $h; $y += 16) { for ($x = 0; $x -lt $w; $x += 16) { [void]$colors.Add($bitmap.GetPixel($x, $y).ToArgb()) } }
    if ($colors.Count -lt 4) { throw 'Desktop capture appears blank; image not saved' }
    $bitmap.Save($Output, [System.Drawing.Imaging.ImageFormat]::Png)
    Write-Host "Captured foreground prototype window with decoded isolated layer: $Output; visual content requires human inspection."
    exit 0
} catch {
    Write-Host "Screenshot unavailable: $($_.Exception.Message)"
    # Preserve bounded application logs in the CI report, even when capture fails.
    foreach ($path in @($stdout, $stderr)) {
        if ($path -and (Test-Path -LiteralPath $path)) {
            try { Get-Content -LiteralPath $path -Tail 20 | ForEach-Object { Write-Host "APP $(Split-Path -Leaf $path): $_" } }
            catch { Write-Host "Could not read capture log: $($_.Exception.Message)" }
        }
    }
    exit 2
} finally {
    if ($graphics) { $graphics.Dispose() }
    if ($bitmap) { $bitmap.Dispose() }
    if ($proc -and !$proc.HasExited) { Stop-Process -Id $proc.Id -Force -ErrorAction SilentlyContinue }
}
