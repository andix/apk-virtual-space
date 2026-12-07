cmake_minimum_required(VERSION 3.22.1)
project(vsclock C CXX ASM)

# ByteHook v1.0.10 dari source (MIT), statis di dalam libvsclock.so supaya 16 KB aligned.
file(GLOB BH_SRC ${CMAKE_CURRENT_SOURCE_DIR}/bytehook/*.c)
add_library(bytehook_static STATIC ${BH_SRC})
target_compile_options(bytehook_static PRIVATE -std=c17 -Oz -ffunction-sections -fdata-sections -fvisibility=hidden -w)
target_include_directories(bytehook_static PUBLIC
        bytehook bytehook/include bytehook/third_party/bsd bytehook/third_party/lss)

add_library(vsclock SHARED vsclock.cpp)
target_compile_options(vsclock PRIVATE -Wall -O2 -fvisibility=hidden)
target_link_libraries(vsclock bytehook_static log)
target_link_options(vsclock PRIVATE "-Wl,-z,max-page-size=16384" "-Wl,--gc-sections" "-Wl,--exclude-libs,ALL")
