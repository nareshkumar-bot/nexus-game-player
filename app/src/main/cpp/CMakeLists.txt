cmake_minimum_required(VERSION 3.18.1)
project("nexus_grab" C)
add_executable(nexus_grab nexus_grab.c)
set_target_properties(nexus_grab PROPERTIES OUTPUT_NAME "libnexus_grab.so" PREFIX "" SUFFIX "")
