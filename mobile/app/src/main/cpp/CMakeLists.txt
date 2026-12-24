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

# Exact llama.cpp API/runtime pin for local Qwen GGUF inference.
include(FetchContent)
set(LLAMA_BUILD_TESTS OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_SERVER OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_COMMON OFF CACHE BOOL "" FORCE)
set(GGML_NATIVE OFF CACHE BOOL "" FORCE)
set(GGML_OPENMP OFF CACHE BOOL "" FORCE)
set(GGML_LLAMAFILE OFF CACHE BOOL "" FORCE)
FetchContent_Declare(llama_cpp
    GIT_REPOSITORY https://github.com/ggml-org/llama.cpp.git
    GIT_TAG b12971
    GIT_SHALLOW TRUE
)
FetchContent_MakeAvailable(llama_cpp)

add_library(friday_llama_b12971 SHARED llama_b12971_jni.cpp)
target_link_libraries(friday_llama_b12971 PRIVATE llama ${log_lib} android)
target_compile_options(friday_llama_b12971 PRIVATE -fexceptions -frtti -fvisibility=hidden)


# Node.js 24 is built for Android by the pinned runtime preparation step and
# packaged inside Friday's APK. The service runs it in the isolated :omniroute
# Android process; no Termux, shell, Docker daemon or external server is used.
set(FRIDAY_NODE_LIBRARY "${CMAKE_CURRENT_SOURCE_DIR}/../jniLibs/${ANDROID_ABI}/libnode.so")
set(FRIDAY_NODE_INCLUDE "${CMAKE_CURRENT_SOURCE_DIR}/node-include")
if(NOT EXISTS "${FRIDAY_NODE_LIBRARY}")
    message(FATAL_ERROR "Friday embedded OmniRoute Node runtime is missing for ABI ${ANDROID_ABI}. Run scripts/prepare_omniroute_android.sh before building.")
endif()
if(NOT EXISTS "${FRIDAY_NODE_INCLUDE}/node.h")
    message(FATAL_ERROR "Friday embedded Node headers are missing. Run scripts/prepare_omniroute_android.sh before building.")
endif()

add_library(friday_node SHARED IMPORTED)
set_target_properties(friday_node PROPERTIES IMPORTED_LOCATION "${FRIDAY_NODE_LIBRARY}")
add_library(friday_omniroute_runtime SHARED omniroute_node_jni.cpp)
target_include_directories(friday_omniroute_runtime PRIVATE "${FRIDAY_NODE_INCLUDE}")
target_compile_options(friday_omniroute_runtime PRIVATE -fexceptions -frtti)
target_link_libraries(friday_omniroute_runtime PRIVATE friday_node ${log_lib} android dl m)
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
