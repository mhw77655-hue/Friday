#include <cuda_runtime.h>
#include <math_constants.h>
#include <cstddef>
#include <cstdint>

namespace {
__global__ void q8_gemv_kernel(const std::int8_t* weights, const float* scales,
                               const float* input, float* output,
                               std::size_t rows, std::size_t columns) {
    const std::size_t row = blockIdx.x;
    if (row >= rows) return;
    __shared__ float partial[256];
    float sum = 0.0F;
    for (std::size_t col = threadIdx.x; col < columns; col += blockDim.x)
        sum += static_cast<float>(weights[row * columns + col]) * input[col];
    partial[threadIdx.x] = sum;
    __syncthreads();
    for (unsigned stride = blockDim.x / 2; stride > 0; stride >>= 1) {
        if (threadIdx.x < stride) partial[threadIdx.x] += partial[threadIdx.x + stride];
        __syncthreads();
    }
    if (threadIdx.x == 0) output[row] = partial[0] * scales[row];
}

__global__ void ternary2_gemv_kernel(const std::uint8_t* packed, const float* scales,
                                     const float* input, float* output,
                                     std::size_t rows, std::size_t columns) {
    const std::size_t row = blockIdx.x;
    if (row >= rows) return;
    const std::size_t row_bytes = (columns + 3U) / 4U;
    __shared__ float partial[256];
    __shared__ int invalid_flags[256];
    float sum = 0.0F;
    int invalid = 0;
    for (std::size_t col = threadIdx.x; col < columns; col += blockDim.x) {
        const std::uint8_t code = (packed[row * row_bytes + col / 4U] >> ((col % 4U) * 2U)) & 3U;
        if (code == 3U) { invalid = 1; continue; }
        const float value = static_cast<float>(static_cast<int>(code) - 1);
        sum += value * input[col];
    }
    partial[threadIdx.x] = sum;
    invalid_flags[threadIdx.x] = invalid;
    __syncthreads();
    for (unsigned stride = blockDim.x / 2; stride > 0; stride >>= 1) {
        if (threadIdx.x < stride) {
            partial[threadIdx.x] += partial[threadIdx.x + stride];
            invalid_flags[threadIdx.x] |= invalid_flags[threadIdx.x + stride];
        }
        __syncthreads();
    }
    if (threadIdx.x == 0) output[row] = invalid_flags[0] ? CUDART_NAN_F : partial[0] * scales[row];
}
}

extern "C" {
int friday_cuda_set_device(int device) noexcept {
    return static_cast<int>(cudaSetDevice(device));
}
int friday_cuda_device_count(int* count) noexcept {
    if (!count) return static_cast<int>(cudaErrorInvalidValue);
    return static_cast<int>(cudaGetDeviceCount(count));
}
int friday_cuda_memory_info(int device, std::size_t* free_bytes, std::size_t* total_bytes) noexcept {
    if (!free_bytes || !total_bytes) return static_cast<int>(cudaErrorInvalidValue);
    cudaError_t error = cudaSetDevice(device);
    if (error != cudaSuccess) return static_cast<int>(error);
    return static_cast<int>(cudaMemGetInfo(free_bytes, total_bytes));
}
int friday_cuda_stream_create(void** output) noexcept {
    if (!output) return static_cast<int>(cudaErrorInvalidValue);
    cudaStream_t stream{};
    cudaError_t error = cudaStreamCreateWithFlags(&stream, cudaStreamNonBlocking);
    if (error == cudaSuccess) *output = reinterpret_cast<void*>(stream);
    return static_cast<int>(error);
}
int friday_cuda_stream_sync(void* stream) noexcept {
    return static_cast<int>(cudaStreamSynchronize(reinterpret_cast<cudaStream_t>(stream)));
}
int friday_cuda_stream_destroy(void* stream) noexcept {
    return static_cast<int>(cudaStreamDestroy(reinterpret_cast<cudaStream_t>(stream)));
}
int friday_cuda_pinned_alloc(std::size_t bytes, void** output) noexcept {
    if (!bytes || !output) return static_cast<int>(cudaErrorInvalidValue);
    return static_cast<int>(cudaHostAlloc(output, bytes, cudaHostAllocPortable));
}
int friday_cuda_pinned_free(void* pointer) noexcept {
    return static_cast<int>(cudaFreeHost(pointer));
}
int friday_cuda_device_alloc(std::size_t bytes, void** output) noexcept {
    if (!bytes || !output) return static_cast<int>(cudaErrorInvalidValue);
    return static_cast<int>(cudaMalloc(output, bytes));
}
int friday_cuda_device_free(void* pointer) noexcept {
    return static_cast<int>(cudaFree(pointer));
}
int friday_cuda_copy_h2d_async(void* device, const void* host, std::size_t bytes, void* stream) noexcept {
    return static_cast<int>(cudaMemcpyAsync(device, host, bytes, cudaMemcpyHostToDevice,
                                             reinterpret_cast<cudaStream_t>(stream)));
}
int friday_cuda_copy_d2h_async(void* host, const void* device, std::size_t bytes, void* stream) noexcept {
    return static_cast<int>(cudaMemcpyAsync(host, device, bytes, cudaMemcpyDeviceToHost,
                                             reinterpret_cast<cudaStream_t>(stream)));
}
int friday_cuda_gemv_q8_device(const std::int8_t* weights, const float* scales,
                               const float* input, float* output,
                               std::size_t rows, std::size_t columns, void* stream) noexcept {
    if (!weights || !scales || !input || !output || !rows || !columns)
        return static_cast<int>(cudaErrorInvalidValue);
    q8_gemv_kernel<<<static_cast<unsigned>(rows), 256, 0, reinterpret_cast<cudaStream_t>(stream)>>>(
        weights, scales, input, output, rows, columns);
    return static_cast<int>(cudaGetLastError());
}
int friday_cuda_gemv_ternary2_device(const std::uint8_t* packed, const float* scales,
                                     const float* input, float* output,
                                     std::size_t rows, std::size_t columns, void* stream) noexcept {
    if (!packed || !scales || !input || !output || !rows || !columns)
        return static_cast<int>(cudaErrorInvalidValue);
    ternary2_gemv_kernel<<<static_cast<unsigned>(rows), 256, 0, reinterpret_cast<cudaStream_t>(stream)>>>(
        packed, scales, input, output, rows, columns);
    return static_cast<int>(cudaGetLastError());
}
}
