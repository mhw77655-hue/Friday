#pragma once
#include <cstddef>
#include <cstdint>

namespace friday::kernels {
bool has_avx2() noexcept;
bool gemv_q8(const std::int8_t* weights, const float* row_scales,
             const float* input, std::size_t rows, std::size_t columns,
             float* output) noexcept;
bool gemv_q8_scalar(const std::int8_t* weights, const float* row_scales,
                    const float* input, std::size_t rows, std::size_t columns,
                    float* output) noexcept;
bool gemv_ternary2(const std::uint8_t* packed_weights, const float* row_scales,
                   const float* input, std::size_t rows, std::size_t columns,
                   float* output) noexcept;
bool gemv_ternary2_scalar(const std::uint8_t* packed_weights, const float* row_scales,
                          const float* input, std::size_t rows, std::size_t columns,
                          float* output) noexcept;
}

extern "C" {
int friday_has_avx2() noexcept;
int friday_gemv_q8(const std::int8_t*, const float*, const float*, std::size_t, std::size_t, float*) noexcept;
int friday_gemv_ternary2(const std::uint8_t*, const float*, const float*, std::size_t, std::size_t, float*) noexcept;
}
