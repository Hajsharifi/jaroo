cmake_minimum_required(VERSION 3.31.6)
project("jaroo_llama" LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 20)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_CXX_EXTENSIONS OFF)

# Android NDK toolchain
set(CMAKE_ANDROID_NDK ${CMAKE_ANDROID_NDK})

# Include directories
include_directories(${CMAKE_CURRENT_SOURCE_DIR})

# llama.cpp source (we'll fetch it at build time or include as submodule)
# For now, create a minimal JNI wrapper that loads llama.cpp dynamically
# Actual llama.cpp integration will be done in Task 16

add_library(
    jaroo_llama
    SHARED
    llama_jni.cpp
)

find_library(
    log-lib
    log
)

target_link_libraries(
    jaroo_llama
    ${log-lib}
)

# Compile options for 16KB page size support (Android 14+)
target_compile_options(jaroo_llama PRIVATE
    -Wall
    -Wextra
    -Wpedantic
    -fPIC
)