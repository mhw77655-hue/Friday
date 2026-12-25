#include "llama.h"

#include <cstdint>
#include <cstdio>
#include <fstream>
#include <iostream>
#include <string>
#include <vector>

int main(int argc, char ** argv) {
    if (argc != 4) {
        std::cerr << "usage: friday_llama_golden MODEL.gguf PROMPT TOKENS_OUT\n";
        return 2;
    }

    llama_backend_init();
    auto model_params = llama_model_default_params();
    model_params.n_gpu_layers = 0;
    model_params.load_mode = LLAMA_LOAD_MODE_MMAP;
    llama_model * model = llama_model_load_from_file(argv[1], model_params);
    if (!model) {
        std::cerr << "llama.cpp could not load the GGUF model\n";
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
    const std::string prompt = argv[2];
    int32_t required = llama_tokenize(vocab, prompt.data(), static_cast<int32_t>(prompt.size()),
                                      nullptr, 0, true, true);
    if (required == INT32_MIN) {
        std::cerr << "llama.cpp prompt tokenization overflow\n";
        llama_free(context);
        llama_model_free(model);
        llama_backend_free();
        return 5;
    }
    if (required < 0) required = -required;
    std::vector<llama_token> tokens(static_cast<size_t>(required));
    const int32_t token_count = llama_tokenize(
        vocab, prompt.data(), static_cast<int32_t>(prompt.size()), tokens.data(),
        static_cast<int32_t>(tokens.size()), true, true);
    if (token_count <= 0) {
        std::cerr << "llama.cpp could not tokenize the fixed prompt\n";
        llama_free(context);
        llama_model_free(model);
        llama_backend_free();
        return 5;
    }
    tokens.resize(static_cast<size_t>(token_count));
    for (llama_token token : tokens) {
        if (token < 0 || token >= vocab_size) {
            std::cerr << "token id outside llama.cpp vocabulary: " << token << "\n";
            llama_free(context);
            llama_model_free(model);
            llama_backend_free();
            return 5;
        }
    }

    std::ofstream token_file(argv[3], std::ios::binary | std::ios::trunc);
    if (!token_file) {
        std::cerr << "could not open token output file\n";
        llama_free(context);
        llama_model_free(model);
        llama_backend_free();
        return 5;
    }
    for (size_t i = 0; i < tokens.size(); ++i) {
        if (i) token_file << ',';
        token_file << tokens[i];
    }
    token_file.close();
    if (!token_file) {
        std::cerr << "could not write token output file\n";
        llama_free(context);
        llama_model_free(model);
        llama_backend_free();
        return 5;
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
