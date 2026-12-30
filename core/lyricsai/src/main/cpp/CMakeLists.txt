cmake_minimum_required(VERSION 3.22.1)
project(velora_tinyasr LANGUAGES C CXX)


# TinyASR (Telegram's on-device speech recognition, GPL-3.0-or-later). Its Rust static library is produced by CI
# into cpp/tinyasr/<abi>/libtinyasr.a with the headers in cpp/tinyasr/include; without it this target is simply skipped
# and the app reports the engine as unavailable.
set(TINYASR_DIR ${CMAKE_CURRENT_SOURCE_DIR}/tinyasr)
if(EXISTS ${TINYASR_DIR}/${ANDROID_ABI}/libtinyasr.a AND EXISTS ${TINYASR_DIR}/include/tinyasr.h)
    add_library(tinyasr STATIC IMPORTED)
    set_target_properties(tinyasr PROPERTIES IMPORTED_LOCATION ${TINYASR_DIR}/${ANDROID_ABI}/libtinyasr.a)
    add_library(velora_tinyasr SHARED tinyasr_jni.cpp)
    target_include_directories(velora_tinyasr PRIVATE ${TINYASR_DIR}/include)
    target_link_libraries(velora_tinyasr tinyasr dl log unwind m c)
endif()
