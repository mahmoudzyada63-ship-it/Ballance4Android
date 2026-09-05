cmake_minimum_required(VERSION 3.22.1)
project(BallanceAndroidApp LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

# Configure default paths to submodules if not provided
if (NOT DEFINED BALLANCED_ROOT)
    get_filename_component(BALLANCED_ROOT "${CMAKE_CURRENT_SOURCE_DIR}/../../../../../native/Ballanced" ABSOLUTE)
endif ()

if (NOT DEFINED SDL_ROOT)
    get_filename_component(SDL_ROOT "${CMAKE_CURRENT_SOURCE_DIR}/../../../../../native/SDL" ABSOLUTE)
endif ()

message(STATUS "Ballance4Android: Ballanced root = ${BALLANCED_ROOT}")
message(STATUS "Ballance4Android: SDL root = ${SDL_ROOT}")

if (NOT EXISTS "${SDL_ROOT}/CMakeLists.txt")
    message(FATAL_ERROR "SDL3 source not found at '${SDL_ROOT}'. Please run scripts/setup_sources.sh (or .ps1) first.")
endif ()

if (NOT EXISTS "${BALLANCED_ROOT}/CMakeLists.txt")
    message(FATAL_ERROR "Ballanced source not found at '${BALLANCED_ROOT}'. Please run scripts/setup_sources.sh (or .ps1) first.")
endif ()

# 1. Add SDL3
set(SDL_SHARED ON CACHE BOOL "Build SDL3 shared library" FORCE)
set(SDL_STATIC OFF CACHE BOOL "Build SDL3 static library" FORCE)
set(SDL_TEST OFF CACHE BOOL "Disable SDL3 tests" FORCE)
add_subdirectory("${SDL_ROOT}" "${CMAKE_CURRENT_BINARY_DIR}/sdl-build" EXCLUDE_FROM_ALL)

# 2. Add Ballanced with Android static runtime mode
set(BALLANCE_BUILD_STATIC ON CACHE BOOL "Build static runtime for Android" FORCE)
set(BALLANCE_BUILD_TESTS OFF CACHE BOOL "Disable tests" FORCE)
set(CKRE_BUILD_BGFX_RASTERIZER ON CACHE BOOL "Build bgfx rasterizer" FORCE)

add_subdirectory("${BALLANCED_ROOT}" "${CMAKE_CURRENT_BINARY_DIR}/ballanced-build")
