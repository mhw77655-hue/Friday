#include "friday_kernels.hpp"
#include <algorithm>
#include <cmath>
#include <limits>

#if (defined(__x86_64__) || defined(__i386__)) && (defined(__GNUC__) || defined(__clang__))
#include <immintrin.h>
#define FRIDAY_X86_TARGET 1
#define FRIDAY_AVX2 __attribute__((target("avx2,fma")))
#else
#define FRIDAY_X86_TARGET 0
#define FRIDAY_AVX2
#endif

namespace friday::kernels {
namespace {
bool valid(const void* weights, const float* scales, const float* input,
           std::size_t rows, std::size_t columns, float* output) noexcept {
    return weights && scales && input && output && rows > 0 && columns > 0;
}
inline float ternary_value(std::uint8_t code) noexcept {
    return static_cast<float>(static_cast<int>(code) - 1);
}
}

bool has_avx2() noexcept {
#if FRIDAY_X86_TARGET
    __builtin_cpu_init();
    return __builtin_cpu_supports("avx2") && __builtin_cpu_supports("fma");
#else
    return false;
#endif
}

bool gemv_q8_scalar(const std::int8_t* w, const float* scales, const float* x,
                    std::size_t rows, std::size_t cols, float* out) noexcept {
    if (!valid(w, scales, x, rows, cols, out)) return false;
    for (std::size_t r = 0; r < rows; ++r) {
        float sum = 0.0F;
        const auto* row = w + r * cols;
        for (std::size_t c = 0; c < cols; ++c) sum += static_cast<float>(row[c]) * x[c];
        out[r] = sum * scales[r];
    }
    return true;
}

bool gemv_ternary2_scalar(const std::uint8_t* packed, const float* scales,
                          const float* x, std::size_t rows, std::size_t cols,
                          float* out) noexcept {
    if (!valid(packed, scales, x, rows, cols, out)) return false;
    const std::size_t row_bytes = (cols + 3U) / 4U;
    for (std::size_t r = 0; r < rows; ++r) {
        float sum = 0.0F;
        const auto* row = packed + r * row_bytes;
        for (std::size_t c = 0; c < cols; ++c) {
            const auto code = static_cast<std::uint8_t>((row[c / 4U] >> ((c % 4U) * 2U)) & 0x3U);
            if (code == 3U) return false;
            sum += ternary_value(code) * x[c];
        }
        out[r] = sum * scales[r];
    }
    return true;
}

#if FRIDAY_X86_TARGET
FRIDAY_AVX2
static bool gemv_q8_avx2(const std::int8_t* w, const float* scales, const float* x,
                         std::size_t rows, std::size_t cols, float* out) noexcept {
    for (std::size_t r = 0; r < rows; ++r) {
        const auto* row = w + r * cols;
        __m256 accum = _mm256_setzero_ps();
        std::size_t c = 0;
        for (; c + 8U <= cols; c += 8U) {
            const __m128i packed = _mm_loadl_epi64(reinterpret_cast<const __m128i*>(row + c));
            const __m256i integers = _mm256_cvtepi8_epi32(packed);
            const __m256 values = _mm256_cvtepi32_ps(integers);
            const __m256 input = _mm256_loadu_ps(x + c);
            accum = _mm256_fmadd_ps(values, input, accum);
        }
        alignas(32) float lanes[8];
        _mm256_store_ps(lanes, accum);
        float sum = lanes[0] + lanes[1] + lanes[2] + lanes[3] +
                    lanes[4] + lanes[5] + lanes[6] + lanes[7];
        for (; c < cols; ++c) sum += static_cast<float>(row[c]) * x[c];
        out[r] = sum * scales[r];
    }
    return true;
}

FRIDAY_AVX2
static bool gemv_ternary2_avx2(const std::uint8_t* packed, const float* scales,
                               const float* x, std::size_t rows, std::size_t cols,
                               float* out) noexcept {
    const std::size_t row_bytes = (cols + 3U) / 4U;
    const __m256i shifts = _mm256_setr_epi32(0, 2, 4, 6, 0, 2, 4, 6);
    const __m256i mask = _mm256_set1_epi32(3);
    const __m256i invalid = _mm256_set1_epi32(3);
    const __m256i one = _mm256_set1_epi32(1);
    for (std::size_t r = 0; r < rows; ++r) {
        const auto* row = packed + r * row_bytes;
        __m256 accum = _mm256_setzero_ps();
        std::size_t c = 0;
        for (; c + 8U <= cols; c += 8U) {
            const std::size_t b = c / 4U;
            const __m256i bytes = _mm256_setr_epi32(row[b], row[b], row[b], row[b],
                                                    row[b + 1U], row[b + 1U], row[b + 1U], row[b + 1U]);
            const __m256i codes = _mm256_and_si256(_mm256_srlv_epi32(bytes, shifts), mask);
            if (_mm256_movemask_ps(_mm256_castsi256_ps(_mm256_cmpeq_epi32(codes, invalid))) != 0)
                return false;
            const __m256 values = _mm256_cvtepi32_ps(_mm256_sub_epi32(codes, one));
            const __m256 input = _mm256_loadu_ps(x + c);
            accum = _mm256_fmadd_ps(values, input, accum);
        }
        alignas(32) float lanes[8];
        _mm256_store_ps(lanes, accum);
        float sum = lanes[0] + lanes[1] + lanes[2] + lanes[3] +
                    lanes[4] + lanes[5] + lanes[6] + lanes[7];
        for (; c < cols; ++c) {
            const auto code = static_cast<std::uint8_t>((row[c / 4U] >> ((c % 4U) * 2U)) & 3U);
            if (code == 3U) return false;
            sum += ternary_value(code) * x[c];
        }
        out[r] = sum * scales[r];
    }
    return true;
}
#endif

bool gemv_q8(const std::int8_t* w, const float* scales, const float* x,
             std::size_t rows, std::size_t cols, float* out) noexcept {
    if (!valid(w, scales, x, rows, cols, out)) return false;
#if FRIDAY_X86_TARGET
    if (has_avx2()) return gemv_q8_avx2(w, scales, x, rows, cols, out);
#endif
    return gemv_q8_scalar(w, scales, x, rows, cols, out);
}

bool gemv_ternary2(const std::uint8_t* packed, const float* scales, const float* x,
                   std::size_t rows, std::size_t cols, float* out) noexcept {
    if (!valid(packed, scales, x, rows, cols, out)) return false;
#if FRIDAY_X86_TARGET
    if (has_avx2()) return gemv_ternary2_avx2(packed, scales, x, rows, cols, out);
#endif
    return gemv_ternary2_scalar(packed, scales, x, rows, cols, out);
}
}

extern "C" int friday_has_avx2() noexcept { return friday::kernels::has_avx2() ? 1 : 0; }
extern "C" int friday_gemv_q8(const std::int8_t* w, const float* s, const float* x,
                               std::size_t r, std::size_t c, float* o) noexcept {
    return friday::kernels::gemv_q8(w,s,x,r,c,o) ? 1 : 0;
}
extern "C" int friday_gemv_ternary2(const std::uint8_t* w, const float* s, const float* x,
                                      std::size_t r, std::size_t c, float* o) noexcept {
    return friday::kernels::gemv_ternary2(w,s,x,r,c,o) ? 1 : 0;
}
