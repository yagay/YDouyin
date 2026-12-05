cmake_minimum_required(VERSION 3.22.1)
project(ydmp3 LANGUAGES C)
# Use a separately supplied, verified Android arm64-v8a shared LAME 3.100 binary.
# This explicitly avoids embedding a guessed/old prebuilt library in the normal build.
if(NOT DEFINED YD_LAME_DIR)
    message(FATAL_ERROR "Set YD_LAME_DIR to the directory containing arm64-v8a/libmp3lame.so")
endif()
add_library(mp3lame SHARED IMPORTED)
set_target_properties(mp3lame PROPERTIES IMPORTED_LOCATION "${YD_LAME_DIR}/${ANDROID_ABI}/libmp3lame.so")
add_library(ydmp3 SHARED mp3_jni.c)
target_link_libraries(ydmp3 PRIVATE mp3lame)
target_link_options(ydmp3 PRIVATE "-Wl,-z,max-page-size=16384")
