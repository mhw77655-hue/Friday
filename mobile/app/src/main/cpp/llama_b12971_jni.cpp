#include <jni.h>
#include <android/log.h>
#include <llama.h>
#include <algorithm>
#include <atomic>
#include <cstdint>
#include <memory>
#include <mutex>
#include <string>
#include <unordered_map>
#include <vector>

#define LOG_TAG "FridayLlamaB12971"
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

namespace {
struct Session {
    llama_model * model = nullptr;
    llama_context * context = nullptr;
    const llama_vocab * vocab = nullptr;
    std::mutex mutex;
    ~Session() {
        if (context) llama_free(context);
        if (model) llama_model_free(model);
    }
};
std::mutex sessions_mutex;
std::unordered_map<jlong, std::shared_ptr<Session>> sessions;
std::atomic<jlong> next_id{1};
std::once_flag backend_once;
std::mutex native_log_mutex;
std::string last_native_error;

void llama_android_log(enum ggml_log_level level, const char * text, void *) {
    const int priority = level == GGML_LOG_LEVEL_ERROR ? ANDROID_LOG_ERROR :
        level == GGML_LOG_LEVEL_WARN ? ANDROID_LOG_WARN :
        level == GGML_LOG_LEVEL_INFO ? ANDROID_LOG_INFO : ANDROID_LOG_DEBUG;
    __android_log_write(priority, LOG_TAG, text ? text : "");
    if (level == GGML_LOG_LEVEL_ERROR || level == GGML_LOG_LEVEL_WARN) {
        std::lock_guard<std::mutex> lock(native_log_mutex);
        last_native_error.append(text ? text : "");
        if (last_native_error.size() > 8192) last_native_error.erase(0, last_native_error.size() - 8192);
    }
}
void throw_java(JNIEnv * env, const char * type, const std::string & message) {
    jclass cls = env->FindClass(type);
    if (cls) env->ThrowNew(cls, message.c_str());
}
std::shared_ptr<Session> get_session(JNIEnv * env, jlong id) {
    std::lock_guard<std::mutex> lock(sessions_mutex);
    auto it = sessions.find(id);
    if (it == sessions.end()) {
        throw_java(env, "java/lang/IllegalStateException", "llama_model_handle_not_found");
        return {};
    }
    return it->second;
}
}

extern "C" JNIEXPORT jlong JNICALL
Java_ai_friday_assistant_model_nativeengine_LlamaCppNative_load(
        JNIEnv * env, jobject, jstring path, jint context_tokens, jint threads) {
    if (!path) { throw_java(env, "java/lang/IllegalArgumentException", "model_path_missing"); return 0; }
    const char * file = env->GetStringUTFChars(path, nullptr);
    if (!file) return 0;
    std::call_once(backend_once, [] { llama_log_set(llama_android_log, nullptr); llama_backend_init(); });
    { std::lock_guard<std::mutex> lock(native_log_mutex); last_native_error.clear(); }
    llama_model_params mp = llama_model_default_params();
    mp.load_mode = LLAMA_LOAD_MODE_MMAP;
    mp.n_gpu_layers = 0;
    llama_model * candidate_model = llama_model_load_from_file(file, mp);
    env->ReleaseStringUTFChars(path, file);
    if (!candidate_model) {
        std::string detail;
        { std::lock_guard<std::mutex> lock(native_log_mutex); detail = last_native_error; }
        if (detail.empty()) detail = "llama.cpp returned a null model without a diagnostic.";
        throw_java(env, "java/lang/IllegalStateException", "llama.cpp b12971 model load failed: " + detail);
        return 0;
    }
    llama_context_params cp = llama_context_default_params();
    cp.n_ctx = static_cast<uint32_t>(std::clamp(context_tokens, 512, 8192));
    cp.n_batch = std::min<uint32_t>(cp.n_ctx, 512);
    cp.n_ubatch = std::min<uint32_t>(cp.n_batch, 128);
    cp.n_threads = std::clamp(threads, 1, 8);
    cp.n_threads_batch = cp.n_threads;
    llama_context * candidate_context = llama_init_from_model(candidate_model, cp);
    if (!candidate_context) {
        llama_model_free(candidate_model);
        std::string detail;
        { std::lock_guard<std::mutex> lock(native_log_mutex); detail = last_native_error; }
        throw_java(env, "java/lang/IllegalStateException", "llama.cpp b12971 context initialization failed: " + detail);
        return 0;
    }
    auto candidate = std::make_shared<Session>();
    candidate->model = candidate_model;
    candidate->context = candidate_context;
    candidate->vocab = llama_model_get_vocab(candidate_model);
    if (!candidate->vocab) {
        throw_java(env, "java/lang/IllegalStateException", "llama.cpp b12971 model has no vocabulary");
        return 0;
    }
    const jlong id = next_id.fetch_add(1);
    {
        std::lock_guard<std::mutex> lock(sessions_mutex);
        sessions.emplace(id, std::move(candidate));
    }
    return id;
}

extern "C" JNIEXPORT jstring JNICALL
Java_ai_friday_assistant_model_nativeengine_LlamaCppNative_generate(
        JNIEnv * env, jobject, jlong id, jstring prompt, jint max_tokens, jint seed) {
    auto session = get_session(env, id);
    if (!session || !prompt) return nullptr;
    const char * raw = env->GetStringUTFChars(prompt, nullptr);
    if (!raw) return nullptr;
    std::string user_text(raw);
    env->ReleaseStringUTFChars(prompt, raw);
    std::lock_guard<std::mutex> lock(session->mutex);

    const char * tmpl = llama_model_chat_template(session->model, nullptr);
    if (!tmpl) {
        throw_java(env, "java/lang/IllegalStateException", "gguf_chat_template_missing");
        return nullptr;
    }
    llama_chat_message message{"user", user_text.c_str()};
    int32_t prompt_size = llama_chat_apply_template(tmpl, &message, 1, true, nullptr, 0);
    if (prompt_size <= 0 || prompt_size > 1'000'000) {
        throw_java(env, "java/lang/IllegalStateException", "gguf_chat_template_unsupported_or_invalid");
        return nullptr;
    }
    std::vector<char> formatted(static_cast<size_t>(prompt_size) + 1);
    int32_t written = llama_chat_apply_template(tmpl, &message, 1, true, formatted.data(), static_cast<int32_t>(formatted.size()));
    if (written < 0 || written > prompt_size) {
        throw_java(env, "java/lang/IllegalStateException", "gguf_chat_template_render_failed");
        return nullptr;
    }
    // llama_tokenize reports the required capacity as a NEGATIVE count when
    // called with a null/undersized buffer. Treating that value as a failure
    // makes every valid prompt fail before prefill.
    const int32_t required_tokens = llama_tokenize(
        session->vocab, formatted.data(), written, nullptr, 0, true, true);
    if (required_tokens >= 0 || required_tokens == INT32_MIN) {
        throw_java(env, "java/lang/IllegalStateException", "llama_tokenization_size_query_failed");
        return nullptr;
    }
    int32_t token_count = -required_tokens;
    if (token_count <= 0 || token_count > static_cast<int32_t>(llama_n_ctx(session->context))) {
        throw_java(env, "java/lang/IllegalArgumentException", "prompt_exceeds_model_context");
        return nullptr;
    }
    std::vector<llama_token> tokens(static_cast<size_t>(token_count));
    const int32_t tokenized = llama_tokenize(
        session->vocab, formatted.data(), written, tokens.data(), token_count, true, true);
    if (tokenized < 0 || tokenized > token_count) {
        throw_java(env, "java/lang/IllegalStateException", "llama_tokenization_failed");
        return nullptr;
    }
    token_count = tokenized;
    llama_memory_clear(llama_get_memory(session->context), true);
    llama_batch batch = llama_batch_init(1, 0, 1);
    std::string output;
    auto decode_token = [&](llama_token token, llama_pos pos, bool logits) -> bool {
        batch.n_tokens = 1;
        batch.token[0] = token;
        batch.pos[0] = pos;
        batch.n_seq_id[0] = 1;
        batch.seq_id[0][0] = 0;
        batch.logits[0] = logits;
        return llama_decode(session->context, batch) == 0;
    };
    for (int32_t i = 0; i < token_count; ++i) {
        if (!decode_token(tokens[static_cast<size_t>(i)], i, i == token_count - 1)) {
            llama_batch_free(batch);
            throw_java(env, "java/lang/IllegalStateException", "llama_prefill_decode_failed");
            return nullptr;
        }
    }
    auto * sampler = llama_sampler_chain_init(llama_sampler_chain_default_params());
    llama_sampler_chain_add(sampler, llama_sampler_init_top_k(40));
    llama_sampler_chain_add(sampler, llama_sampler_init_top_p(0.9f, 1));
    llama_sampler_chain_add(sampler, llama_sampler_init_temp(0.7f));
    llama_sampler_chain_add(sampler, llama_sampler_init_dist(static_cast<uint32_t>(seed)));
    const int limit = std::clamp(max_tokens, 1, 2048);
    for (int i = 0; i < limit; ++i) {
        llama_token token = llama_sampler_sample(sampler, session->context, -1);
        if (llama_vocab_is_eog(session->vocab, token)) break;
        std::vector<char> piece(256);
        int n = llama_token_to_piece(session->vocab, token, piece.data(),
                                     static_cast<int32_t>(piece.size()), 0, true);
        if (n < 0) {
            piece.resize(static_cast<size_t>(-n));
            n = llama_token_to_piece(session->vocab, token, piece.data(),
                                     static_cast<int32_t>(piece.size()), 0, true);
        }
        if (n < 0) {
            llama_sampler_free(sampler);
            llama_batch_free(batch);
            throw_java(env, "java/lang/IllegalStateException", "llama_token_to_piece_failed");
            return nullptr;
        }
        if (n > 0) output.append(piece.data(), static_cast<size_t>(n));
        if (!decode_token(token, token_count + i, true)) {
            llama_sampler_free(sampler);
            llama_batch_free(batch);
            throw_java(env, "java/lang/IllegalStateException", "llama_generation_decode_failed");
            return nullptr;
        }
    }
    llama_sampler_free(sampler);
    llama_batch_free(batch);
    return env->NewStringUTF(output.c_str());
}

extern "C" JNIEXPORT void JNICALL
Java_ai_friday_assistant_model_nativeengine_LlamaCppNative_unload(JNIEnv * env, jobject, jlong id) {
    std::shared_ptr<Session> removed;
    {
        std::lock_guard<std::mutex> lock(sessions_mutex);
        auto it = sessions.find(id);
        if (it == sessions.end()) return;
        removed = std::move(it->second);
        sessions.erase(it);
    }
    removed.reset();
}


extern "C" JNIEXPORT jstring JNICALL
Java_ai_friday_assistant_model_nativeengine_LlamaCppNative_nativeBuildRevision(JNIEnv * env, jobject) {
    return env->NewStringUTF(FRIDAY_LLAMA_PINNED_COMMIT);
}

extern "C" JNIEXPORT jstring JNICALL
Java_ai_friday_assistant_model_nativeengine_LlamaCppNative_nativeSystemInfo(JNIEnv * env, jobject) {
    const char * info = llama_print_system_info();
    return env->NewStringUTF(info ? info : "");
}
