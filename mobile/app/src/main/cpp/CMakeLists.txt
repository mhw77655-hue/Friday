cmake_minimum_required(VERSION 3.22)
project(friday_native LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 20)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_CXX_EXTENSIONS OFF)

# Friday's selected offline language engine is the separately packaged,
# pure-AArch64 llm.asm worker. It is launched inside the isolated :inference
# process and does not use JNI, llama.cpp, Ollama or a network service.
#
# Keep only the optional speech VAD JNI target in this CMake project. The old
# llama.cpp JNI sources remain in the repository as migration history but are
# deliberately not fetched, compiled, linked or packaged as a production
# inference dependency.

add_compile_options(-O2 -g0)

find_library(log_lib log REQUIRED)
find_library(android_lib android REQUIRED)
find_library(cxx_shared_lib c++_shared REQUIRED)

# The Gradle prepareOmniRouteNodeMobileSdk task extracts the checksum-pinned
# Node 24 full Android SDK into this generated directory before CMake config.
set(NODE_MOBILE_SDK_ROOT "${CMAKE_CURRENT_SOURCE_DIR}/../../../build/generated/omniroute-node-mobile")
set(NODE_MOBILE_LIBRARY "${NODE_MOBILE_SDK_ROOT}/jniLibs/${ANDROID_ABI}/libnode.so")
if(NOT EXISTS "${NODE_MOBILE_LIBRARY}")
    message(FATAL_ERROR "Pinned Node Mobile SDK missing for ${ANDROID_ABI}; run prepareOmniRouteNodeMobileSdk.")
endif()

add_library(friday_node_mobile SHARED IMPORTED GLOBAL)
set_target_properties(friday_node_mobile PROPERTIES IMPORTED_LOCATION "${NODE_MOBILE_LIBRARY}")

add_library(friday_omniroute_node_jni SHARED
    omniroute/omniroute_node_jni.cpp
)
target_include_directories(friday_omniroute_node_jni PRIVATE
    "${NODE_MOBILE_SDK_ROOT}/include/node"
)
target_link_libraries(friday_omniroute_node_jni PRIVATE
    friday_node_mobile
    ${log_lib}
    ${android_lib}
    ${cxx_shared_lib}
)
target_compile_options(friday_omniroute_node_jni PRIVATE
    -fvisibility=hidden
    -fexceptions
    -frtti
)
find_library(onnxruntime_lib onnxruntime
    PATHS ${CMAKE_SOURCE_DIR}/../../jniLibs/${ANDROID_ABI}
    NO_DEFAULT_PATH
)
if(onnxruntime_lib)
    add_library(friday_silero_vad SHARED
        silero_vad/silero_vad_jni.cpp
        silero_vad/silero_vad_engine.cpp
    )
    target_link_libraries(friday_silero_vad PRIVATE ${onnxruntime_lib} ${log_lib} android)
    target_include_directories(friday_silero_vad PRIVATE
        ${CMAKE_SOURCE_DIR}
        ${CMAKE_SOURCE_DIR}/silero_vad
    )
    target_compile_options(friday_silero_vad PRIVATE -fvisibility=hidden)
endif()
