# ==============================================================================
# Ballance4Android - Sources Setup Script (PowerShell for Windows)
# Clones the upstream repositories and applies the required Android patches.
# ==============================================================================

$ErrorActionPreference = "Stop"
$ScriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$RootDir = Split-Path -Parent $ScriptDir
$NativeDir = Join-Path $RootDir "native"
$PatchesDir = Join-Path $RootDir "patches"

Write-Host "=== Ballance4Android: Preparing Native Dependencies ===" -ForegroundColor Cyan

if (-not (Test-Path $NativeDir)) {
    New-Item -ItemType Directory -Path $NativeDir | Out-Null
}

# 1. Clone Ballanced
$BallancedDir = Join-Path $NativeDir "Ballanced"
if (-not (Test-Path (Join-Path $BallancedDir ".git"))) {
    Write-Host "Cloning Ballanced..." -ForegroundColor Yellow
    git clone --branch sdl --recurse-submodules https://github.com/doyaGu/Ballanced.git $BallancedDir
} else {
    Write-Host "Updating Ballanced submodules..." -ForegroundColor Yellow
    git -C $BallancedDir submodule update --init --recursive
}

# 2. Clone SDL3
$SdlDir = Join-Path $NativeDir "SDL"
if (-not (Test-Path (Join-Path $SdlDir ".git"))) {
    Write-Host "Cloning SDL3..." -ForegroundColor Yellow
    git clone https://github.com/libsdl-org/SDL.git $SdlDir
} else {
    Write-Host "SDL3 already present." -ForegroundColor Yellow
}

# 3. Apply Android Patches
Write-Host "Applying Android patches..." -ForegroundColor Yellow
try { git -C $BallancedDir apply --unidiff-zero (Join-Path $PatchesDir "ballanced-android.patch") } catch { Write-Host "Ballanced patch already applied or clean." }
try { git -C (Join-Path $BallancedDir "Source\Player") apply --unidiff-zero (Join-Path $PatchesDir "player-android.patch") } catch { Write-Host "Player patch already applied or clean." }
try { git -C (Join-Path $BallancedDir "Source\RenderEngine") apply --unidiff-zero (Join-Path $PatchesDir "renderengine-android.patch") } catch { Write-Host "RenderEngine patch already applied or clean." }
try { git -C (Join-Path $BallancedDir "Source\VxMath") apply --unidiff-zero (Join-Path $PatchesDir "vxmath-android.patch") } catch { Write-Host "VxMath patch already applied or clean." }

Write-Host "=== Native dependencies configured successfully ===" -ForegroundColor Green
