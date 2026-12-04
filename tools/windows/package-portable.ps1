param(
    [string]$NativeDir = 'out/native/Release',
    [string]$AngleDir = 'vcpkg_installed/x64-windows'
)
$ErrorActionPreference = 'Stop'
$root = (Resolve-Path (Join-Path $PSScriptRoot '../..')).Path
Set-Location $root
$native = (Resolve-Path $NativeDir).Path
$angle = (Resolve-Path $AngleDir).Path
$resources = Join-Path $root 'desktop/build/package-resources/common'
New-Item -ItemType Directory -Force $resources | Out-Null
foreach ($dll in @('vibetoon_native.dll', 'libEGL.dll', 'libGLESv2.dll')) {
    $src = Join-Path $native $dll
    if (!(Test-Path $src)) { throw "Missing $src" }
    Copy-Item $src (Join-Path $resources $dll) -Force
}
& .\gradlew.bat :desktop:createDistributable --no-daemon
if ($LASTEXITCODE -ne 0) { throw "createDistributable failed: $LASTEXITCODE" }
$app = Join-Path $root 'desktop/build/compose/binaries/main/app/VibeToonPreview'
$exe = Join-Path $app 'VibeToonPreview.exe'
if (!(Test-Path $exe)) { throw "Missing $exe" }
# Windows dependency search finds ANGLE beside the executable; JNI is loaded from resources.
Copy-Item (Join-Path $native 'libEGL.dll') $app -Force
Copy-Item (Join-Path $native 'libGLESv2.dll') $app -Force
Copy-Item LICENSE,THIRD_PARTY_NOTICES.txt $app -Force
$licenses = Join-Path $app 'licenses'; New-Item -ItemType Directory -Force $licenses | Out-Null
Copy-Item (Join-Path $angle 'share/angle/copyright') (Join-Path $licenses 'ANGLE.txt') -Force
Copy-Item 'app/src/main/cpp/third_party/psd_sdk/LICENSE' (Join-Path $licenses 'PSD-SDK.txt') -Force
Copy-Item 'desktop/src/main/resources/licenses/jcodec/LICENSE' (Join-Path $licenses 'JCodec.txt') -Force
Copy-Item 'desktop/src/main/resources/assets/catppuccin/LICENSE' (Join-Path $licenses 'Catppuccin.txt') -Force
Copy-Item 'desktop/src/main/resources/assets/tabler/LICENSE' (Join-Path $licenses 'Tabler.txt') -Force
Write-Host "Experimental portable application image: $app (not a release licensing audit)"
