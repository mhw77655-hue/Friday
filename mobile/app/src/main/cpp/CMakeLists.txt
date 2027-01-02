cmake_minimum_required(VERSION 3.22)
project(friday_native LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 20)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_CXX_EXTENSIONS OFF)

# Friday's current production inference path remains the existing ASM
# worker until the model-neutral llama.cpp backend is integrated and accepted.
# This target builds the pinned llama.cpp JNI foundation only; it does not
# switch InferenceService or claim a model has loaded. Streaming, cancellation,
# model-specific templates and admission are implemented in a later backend slice.
# The optional speech VAD target remains independent.

add_compile_options(-O2 -g0)

find_library(log_lib log REQUIRED)

# First model-neutral GGUF runtime foundation. Pin the upstream tag and verify
# the resolved commit so a moved tag or unexpected checkout fails closed.
include(FetchContent)
set(LLAMA_BUILD_TESTS OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_SERVER OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_COMMON OFF CACHE BOOL "" FORCE)
set(GGML_NATIVE OFF CACHE BOOL "" FORCE)
set(GGML_OPENMP OFF CACHE BOOL "" FORCE)
set(GGML_LLAMAFILE OFF CACHE BOOL "" FORCE)
set(GGML_CUDA OFF CACHE BOOL "" FORCE)
set(GGML_VULKAN OFF CACHE BOOL "" FORCE)
set(GGML_OPENCL OFF CACHE BOOL "" FORCE)
FetchContent_Declare(friday_llama_cpp
    GIT_REPOSITORY https://github.com/ggml-org/llama.cpp.git
    GIT_TAG b12971
    GIT_SHALLOW TRUE
)
FetchContent_MakeAvailable(friday_llama_cpp)
execute_process(
    COMMAND git -C ${friday_llama_cpp_SOURCE_DIR} rev-parse HEAD
    OUTPUT_VARIABLE FRIDAY_LLAMA_ACTUAL_COMMIT
    OUTPUT_STRIP_TRAILING_WHITESPACE
    RESULT_VARIABLE FRIDAY_LLAMA_GIT_RESULT
)
if(NOT FRIDAY_LLAMA_GIT_RESULT EQUAL 0 OR NOT FRIDAY_LLAMA_ACTUAL_COMMIT STREQUAL "b9fcf77a499205b15bed35b7b2f3495571bca8cf")
    message(FATAL_ERROR "Friday requires llama.cpp b12971 commit b9fcf77a499205b15bed35b7b2f3495571bca8cf; got '${FRIDAY_LLAMA_ACTUAL_COMMIT}'.")
endif()

add_library(friday_llama_b12971 SHARED llama_b12971_jni.cpp)
target_link_libraries(friday_llama_b12971 PRIVATE llama ${log_lib} android)
target_compile_options(friday_llama_b12971 PRIVATE -fexceptions -frtti -fvisibility=hidden)
target_compile_definitions(friday_llama_b12971 PRIVATE
    FRIDAY_LLAMA_PINNED_COMMIT="b9fcf77a499205b15bed35b7b2f3495571bca8cf"
)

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
