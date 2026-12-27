cmake_minimum_required(VERSION 3.22.1)
project(stockfish_jni LANGUAGES CXX)

set(SF_ROOT "${CMAKE_CURRENT_SOURCE_DIR}/../../../../Vendor/stockfish")

add_library(stockfish_static STATIC IMPORTED)
set_target_properties(stockfish_static PROPERTIES
    IMPORTED_LOCATION "${SF_ROOT}/libstockfish.a"
)

add_library(stockfish_jni SHARED
    stockfish_jni.cpp
)

target_include_directories(stockfish_jni PRIVATE
    "${SF_ROOT}/src"
)

target_compile_options(stockfish_jni PRIVATE
    -std=c++17
    -O3
    -DNDEBUG
    -fno-exceptions
    -DIS_64BIT
    -DUSE_POPCNT
    -DUSE_NEON=8
    -DUSE_PTHREADS
)

target_link_libraries(stockfish_jni
    stockfish_static
    log
    android
)
