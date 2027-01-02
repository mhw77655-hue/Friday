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

# Node.js 24 is built for Android by the pinned runtime preparation step.
# The standalone PIE launcher is packaged as libfridaynode.so beside libnode.so
# in nativeLibraryDir, then symlinked into Friday's private terminal PATH. The
# production :omniroute service starts that executable under the terminal's
# process-group supervisor; there is no second JNI-hosted Node authority.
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
