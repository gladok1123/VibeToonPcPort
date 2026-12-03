cmake_minimum_required(VERSION 3.22)
project(angle_smoke LANGUAGES CXX)

find_package(unofficial-angle CONFIG REQUIRED)

add_executable(angle_smoke main.cpp)
target_link_libraries(angle_smoke PRIVATE
    unofficial::angle::libEGL
    unofficial::angle::libGLESv2
)
