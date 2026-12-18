#include "llama.h"

#include <cerrno>
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <iostream>
#include <sstream>
#include <string>
#include <vector>

static bool parse_tokens(const char * text, std::vector<llama_token> & tokens) {
    std::stringstream input(text);
    std::string part;
    while (std::getline(input, part, ',')) {
        if (part.empty()) return false;
        char * end = nullptr;
        errno = 0;
        long value = std::strtol(part.c_str(), &end, 10);
        if (errno || end == part.c_str() || *end || value < 0 || value > INT32_MAX) return false;
        tokens.push_back(static_cast<llama_token>(value));
    }
    return !tokens.empty();
}

int main(int argc, char ** argv) {
    if (argc != 3) {
        std::cerr << "usage: friday_llama_golden MODEL.gguf TOKEN_IDS\n";
        return 2;
    }
    std::vector<llama_token> tokens;
    if (!parse_tokens(argv[2], tokens)) {
        std::cerr << "invalid token id list\n";
        return 2;
    }

    llama_backend_init();
    auto model_params = llama_model_default_params();
    model_params.n_gpu_layers = 0;
    model_params.load_mode = LLAMA_LOAD_MODE_MMAP;
    llama_model * model = llama_model_load_from_file(argv[1], model_params);
    if (!model) {
        std::cerr << "llama.cpp could not load the GGUF fixture\n";
        llama_backend_free();
        return 3;
    }

    auto context_params = llama_context_default_params();
    context_params.n_ctx = 256;
    context_params.n_batch = 256;
    context_params.n_ubatch = 256;
    context_params.n_threads = 2;
    context_params.n_threads_batch = 2;
    context_params.no_perf = true;
    llama_context * context = llama_init_from_model(model, context_params);
    if (!context) {
        std::cerr << "llama.cpp could not create an inference context\n";
        llama_model_free(model);
        llama_backend_free();
        return 4;
    }

    const llama_vocab * vocab = llama_model_get_vocab(model);
    const int32_t vocab_size = llama_vocab_n_tokens(vocab);
    for (llama_token token : tokens) {
        if (token < 0 || token >= vocab_size) {
            std::cerr << "token id outside llama.cpp vocabulary: " << token << "\n";
            llama_free(context);
            llama_model_free(model);
            llama_backend_free();
            return 5;
        }
    }

    llama_batch batch = llama_batch_get_one(tokens.data(), static_cast<int32_t>(tokens.size()));
    const int decode_status = llama_decode(context, batch);
    if (decode_status != 0) {
        std::cerr << "llama.cpp decode failed: " << decode_status << "\n";
        llama_free(context);
        llama_model_free(model);
        llama_backend_free();
        return 6;
    }
    const float * logits = llama_get_logits_ith(context, -1);
    if (!logits || std::fwrite(logits, sizeof(float), static_cast<size_t>(vocab_size), stdout) !=
                       static_cast<size_t>(vocab_size)) {
        std::cerr << "could not emit complete llama.cpp first-token logits\n";
        llama_free(context);
        llama_model_free(model);
        llama_backend_free();
        return 7;
    }

    llama_free(context);
    llama_model_free(model);
    llama_backend_free();
    return 0;
}
