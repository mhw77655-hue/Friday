cmake_minimum_required(VERSION 3.20)
project(friday_native_kernels LANGUAGES CXX)
add_library(friday_kernels STATIC friday_kernels.cpp)
target_compile_features(friday_kernels PUBLIC cxx_std_20)
target_include_directories(friday_kernels PUBLIC ${CMAKE_CURRENT_SOURCE_DIR})
add_executable(friday_kernels_test friday_kernels_test.cpp)
target_link_libraries(friday_kernels_test PRIVATE friday_kernels)
enable_testing()
add_test(NAME friday_kernels_test COMMAND friday_kernels_test)

include(CheckLanguage)
check_language(CUDA)
if(CMAKE_CUDA_COMPILER)
  enable_language(CUDA)
  add_library(friday_cuda_transfer STATIC friday_cuda_transfer.cu)
  target_compile_features(friday_cuda_transfer PUBLIC cxx_std_17)
  target_include_directories(friday_cuda_transfer PUBLIC ${CMAKE_CURRENT_SOURCE_DIR})
  set_target_properties(friday_cuda_transfer PROPERTIES
    CUDA_STANDARD 17
    CUDA_STANDARD_REQUIRED ON
    CUDA_SEPARABLE_COMPILATION ON)
endif()
