cmake_minimum_required(VERSION 3.22.1)
project(nightstack_native LANGUAGES CXX)
add_library(nightstack_native SHARED registration.cpp)
target_compile_features(nightstack_native PRIVATE cxx_std_17)
target_compile_options(nightstack_native PRIVATE -O3 -fno-fast-math -ffp-contract=off -Wall -Wextra)
# Android 15+ 16 KiB page-size compatibility, including older NDK linkers.
target_link_options(nightstack_native PRIVATE -Wl,-z,max-page-size=16384)
