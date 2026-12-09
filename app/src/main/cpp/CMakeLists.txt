# JNI bridge to Xert's native engine. Only built when the private library is present
# (xert-engine/android/<abi>/libxertengine.a, see README "Xert engine").
cmake_minimum_required(VERSION 3.22.1)
project(xert_jni C CXX)

set(XERT_DIR "${XERT_ENGINE_DIR}/android/${ANDROID_ABI}")

add_library(xertengine STATIC IMPORTED)
set_target_properties(xertengine PROPERTIES IMPORTED_LOCATION "${XERT_DIR}/libxertengine.a")

add_library(xert_jni SHARED xert_jni.c)
target_include_directories(xert_jni PRIVATE "${XERT_DIR}")
target_link_libraries(xert_jni xertengine m log)
# The engine is C++ inside, so link with the C++ runtime.
set_target_properties(xert_jni PROPERTIES LINKER_LANGUAGE CXX)
# 16 KB page alignment (required by newer Android, harmless on Karoo).
target_link_options(xert_jni PRIVATE "-Wl,-z,max-page-size=16384")
