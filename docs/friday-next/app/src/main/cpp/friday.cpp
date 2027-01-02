#include <jni.h>
#include <string>
#include <vector>
#include "llama.h"

static llama_model *model = nullptr;

extern "C" JNIEXPORT jboolean JNICALL
Java_ai_friday_next_MainActivity_load(JNIEnv *env, jobject, jstring path) {
  llama_backend_init();
  if (model) llama_model_free(model);
  const char *p = env->GetStringUTFChars(path, nullptr);
  llama_model_params mp = llama_model_default_params();
  mp.use_mmap = true; // weights stay file-backed and are paged in on demand
  model = llama_model_load_from_file(p, mp);
  env->ReleaseStringUTFChars(path, p);
  return model != nullptr;
}

extern "C" JNIEXPORT jbyteArray JNICALL
Java_ai_friday_next_MainActivity_generate(JNIEnv *env, jobject, jbyteArray input) {
  std::string prompt(env->GetArrayLength(input), '\0');
  env->GetByteArrayRegion(input, 0, prompt.size(), (jbyte *) &prompt[0]);
  std::string out;
  const llama_vocab *vocab = llama_model_get_vocab(model);
  std::vector<llama_token> tok(prompt.size() + 16);
  int n = llama_tokenize(vocab, prompt.data(), prompt.size(), tok.data(), tok.size(), true, true);
  if (n > 0 && n < 3500) {
    llama_context_params cp = llama_context_default_params();
    cp.n_ctx = 4096;
    cp.n_batch = 4096;
    cp.n_threads = 4;
    cp.n_threads_batch = 4;
    llama_context *ctx = llama_init_from_model(model, cp);
    if (ctx) {
      llama_sampler *s = llama_sampler_chain_init(llama_sampler_chain_default_params());
      llama_sampler_chain_add(s, llama_sampler_init_top_p(0.9f, 1));
      llama_sampler_chain_add(s, llama_sampler_init_temp(0.7f));
      llama_sampler_chain_add(s, llama_sampler_init_dist(LLAMA_DEFAULT_SEED));
      llama_batch batch = llama_batch_get_one(tok.data(), n);
      llama_token next;
      for (int i = 0; i < 300; i++) {
        if (llama_decode(ctx, batch) != 0) break;
        next = llama_sampler_sample(s, ctx, -1);
        if (llama_vocab_is_eog(vocab, next)) break;
        char buf[256];
        int len = llama_token_to_piece(vocab, next, buf, sizeof(buf), 0, false);
        if (len > 0) out.append(buf, len);
        batch = llama_batch_get_one(&next, 1);
      }
      llama_sampler_free(s);
      llama_free(ctx);
    }
  }
  jbyteArray result = env->NewByteArray(out.size());
  env->SetByteArrayRegion(result, 0, out.size(), (const jbyte *) out.data());
  return result;
}
