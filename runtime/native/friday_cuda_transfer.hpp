#pragma once
#include <cstddef>
#include <cstdint>
extern "C" {
int friday_cuda_device_count(int*) noexcept;
int friday_cuda_set_device(int) noexcept;
int friday_cuda_memory_info(int, std::size_t*, std::size_t*) noexcept;
int friday_cuda_stream_create(void**) noexcept;
int friday_cuda_stream_sync(void*) noexcept;
int friday_cuda_stream_destroy(void*) noexcept;
int friday_cuda_pinned_alloc(std::size_t, void**) noexcept;
int friday_cuda_pinned_free(void*) noexcept;
int friday_cuda_device_alloc(std::size_t, void**) noexcept;
int friday_cuda_device_free(void*) noexcept;
int friday_cuda_copy_h2d_async(void*, const void*, std::size_t, void*) noexcept;
int friday_cuda_copy_d2h_async(void*, const void*, std::size_t, void*) noexcept;
int friday_cuda_gemv_q8_device(const std::int8_t*, const float*, const float*, float*, std::size_t, std::size_t, void*) noexcept;
int friday_cuda_gemv_ternary2_device(const std::uint8_t*, const float*, const float*, float*, std::size_t, std::size_t, void*) noexcept;
}
