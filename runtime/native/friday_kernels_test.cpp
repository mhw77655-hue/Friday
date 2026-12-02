#include "friday_kernels.hpp"
#include <cassert>
#include <cmath>
#include <cstdint>
#include <iostream>
#include <vector>

static void put_code(std::vector<std::uint8_t>& bytes, std::size_t index, std::uint8_t code) {
    bytes[index / 4U] |= static_cast<std::uint8_t>((code & 3U) << ((index % 4U) * 2U));
}
static bool near(float a, float b) { return std::fabs(a - b) < 1.0e-4F; }

int main() {
    constexpr std::size_t rows = 2, cols = 13;
    const float x[cols] = {0.5F,-1.0F,2.0F,0.25F,1.5F,-0.5F,3.0F,2.0F,-2.0F,0.75F,1.0F,-1.5F,0.2F};
    const float scales[rows] = {0.125F,0.25F};
    const std::int8_t q8[rows * cols] = {
        1,-2,3,4,-5,6,-7,8,9,-10,11,-12,13,
        -1,2,-3,-4,5,-6,7,-8,-9,10,-11,12,-13
    };
    float scalar[rows]{}, optimized[rows]{};
    assert(friday::kernels::gemv_q8_scalar(q8,scales,x,rows,cols,scalar));
    assert(friday::kernels::gemv_q8(q8,scales,x,rows,cols,optimized));
    for (std::size_t r=0;r<rows;++r) assert(near(scalar[r],optimized[r]));

    std::vector<std::uint8_t> packed(rows * ((cols + 3U) / 4U), 0);
    for (std::size_t r=0;r<rows;++r)
        for (std::size_t c=0;c<cols;++c) put_code(packed, r * ((cols + 3U) / 4U) * 4U + c,
                                                   static_cast<std::uint8_t>((r + c) % 3U));
    assert(friday::kernels::gemv_ternary2_scalar(packed.data(),scales,x,rows,cols,scalar));
    assert(friday::kernels::gemv_ternary2(packed.data(),scales,x,rows,cols,optimized));
    for (std::size_t r=0;r<rows;++r) assert(near(scalar[r],optimized[r]));

    packed[0] = static_cast<std::uint8_t>((packed[0] & 0x3fU) | 0xc0U);
    assert(!friday::kernels::gemv_ternary2_scalar(packed.data(),scales,x,rows,cols,scalar));
    assert(!friday::kernels::gemv_ternary2(packed.data(),scales,x,rows,cols,optimized));
    assert(!friday::kernels::gemv_q8(nullptr,scales,x,rows,cols,optimized));
    std::cout << "Friday native kernels OK; AVX2=" << friday::kernels::has_avx2() << "\n";
    return 0;
}
