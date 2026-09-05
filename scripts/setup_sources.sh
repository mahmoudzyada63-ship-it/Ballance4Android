#!/usr/bin/env bash
set -e

# ==============================================================================
# Ballance4Android - Sources Setup Script (Linux / macOS / Git Bash)
# Clones the upstream repositories and applies the required Android patches.
# ==============================================================================

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
NATIVE_DIR="$ROOT_DIR/native"
PATCHES_DIR="$ROOT_DIR/patches"

echo "=== Ballance4Android: Preparing Native Dependencies ==="
mkdir -p "$NATIVE_DIR"

# 1. Clone Ballanced (branch sdl, with nested submodules)
if [ ! -d "$NATIVE_DIR/Ballanced/.git" ]; then
    echo "Cloning Ballanced..."
    git clone --branch sdl --recurse-submodules https://github.com/doyaGu/Ballanced.git "$NATIVE_DIR/Ballanced"
else
    echo "Ballanced already exists, updating submodules..."
    git -C "$NATIVE_DIR/Ballanced" submodule update --init --recursive
fi

# 2. Clone SDL3
if [ ! -d "$NATIVE_DIR/SDL/.git" ]; then
    echo "Cloning SDL3..."
    git clone https://github.com/libsdl-org/SDL.git "$NATIVE_DIR/SDL"
else
    echo "SDL3 already exists."
fi

# 3. Apply Android Patches
echo "Applying Android patches..."
git -C "$NATIVE_DIR/Ballanced" apply --unidiff-zero "$PATCHES_DIR/ballanced-android.patch" || echo "Ballanced patch already applied or clean."
git -C "$NATIVE_DIR/Ballanced/Source/Player" apply --unidiff-zero "$PATCHES_DIR/player-android.patch" || echo "Player patch already applied or clean."
git -C "$NATIVE_DIR/Ballanced/Source/RenderEngine" apply --unidiff-zero "$PATCHES_DIR/renderengine-android.patch" || echo "RenderEngine patch already applied or clean."
git -C "$NATIVE_DIR/Ballanced/Source/VxMath" apply --unidiff-zero "$PATCHES_DIR/vxmath-android.patch" || echo "VxMath patch already applied or clean."

echo "=== Native dependencies configured successfully ==="
