cmake_minimum_required(VERSION 3.22.1)
project(synthe2600 CXX)

set(CMAKE_CXX_STANDARD 17)
find_package(oboe REQUIRED CONFIG)

add_library(synthe2600 SHARED jni.cpp)
# -O2 fixé : sans lui, l'APK debug compile sans optimisation et le son craque.
target_compile_options(synthe2600 PRIVATE -O2 -Wall)
target_link_libraries(synthe2600 oboe::oboe log android)
