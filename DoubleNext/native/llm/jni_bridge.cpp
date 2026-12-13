#include <jni.h>
#include <algorithm>
#include <atomic>
#include <cstdint>
#include <mutex>
#include <string>
#include <vector>
#include "llama.h"

namespace {
std::mutex g_mutex;
std::once_flag g_backend_once;
std::atomic<bool> g_cancel{false};
llama_model * g_model = nullptr;
llama_context * g_context = nullptr;
uint32_t g_context_size = 4096;
uint32_t g_batch_size = 512;

std::string fromJava(JNIEnv * env, jstring value) {
    if (value == nullptr) return {};
    const char * chars = env->GetStringUTFChars(value, nullptr);
    if (chars == nullptr) return {};
    std::string result(chars);
    env->ReleaseStringUTFChars(value, chars);
    return result;
}
jstring toJava(JNIEnv * env, const std::string & value) {
    return env->NewStringUTF(value.c_str());
}
jstring throwError(JNIEnv * env, const std::string & value) {
    jclass cls = env->FindClass("java/lang/IllegalStateException");
    if (cls != nullptr) { env->ThrowNew(cls, value.c_str()); env->DeleteLocalRef(cls); }
    return nullptr;
}
void unloadLocked() {
    if (g_context != nullptr) { llama_free(g_context); g_context = nullptr; }
    if (g_model != nullptr) { llama_model_free(g_model); g_model = nullptr; }
    g_context_size = 4096;
    g_batch_size = 512;
}
bool setBatch(llama_batch_ext * batch, const llama_token * tokens, int32_t count, llama_pos firstPosition) {
    if (batch == nullptr || tokens == nullptr || count <= 0) return false;
    llama_batch_ext_clear(batch);
    for (int32_t i = 0; i < count; ++i) {
        const int32_t index = llama_batch_ext_add_token(batch, 0, tokens[i]);
        if (index < 0) return false;
        const llama_pos position = firstPosition + i;
        if (!llama_batch_ext_set_pos(batch, index, &position)) return false;
    }
    return llama_batch_ext_set_output_logits(batch, count - 1, true);
}
std::string tokenPiece(const llama_vocab * vocab, llama_token token) {
    char small[256];
    int32_t count = llama_token_to_piece(vocab, token, small, sizeof(small), 0, false);
    if (count >= 0) return std::string(small, static_cast<size_t>(count));
    std::vector<char> large(static_cast<size_t>(-count));
    count = llama_token_to_piece(vocab, token, large.data(), static_cast<int32_t>(large.size()), 0, false);
    if (count < 0) return {};
    return std::string(large.data(), static_cast<size_t>(count));
}
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_doubleassistant_runtime_LlamaCppEngine_nativeLoadModel(JNIEnv * env, jobject, jstring modelPath, jint contextSize, jint threads) {
    std::lock_guard<std::mutex> lock(g_mutex);
    unloadLocked();
    const std::string path = fromJava(env, modelPath);
    if (path.empty()) return throwError(env, "Model path is empty.");
    std::call_once(g_backend_once, [] { llama_backend_init(); });
    llama_model_params modelParams = llama_model_default_params();
    modelParams.n_gpu_layers = 0;
    g_model = llama_model_load_from_file(path.c_str(), modelParams);
    if (g_model == nullptr) return throwError(env, "llama.cpp could not load this GGUF model.");
    g_context_size = static_cast<uint32_t>(std::clamp(contextSize, 2048, 8192));
    g_batch_size = 512;
    llama_context_params contextParams = llama_context_default_params();
    contextParams.n_ctx = g_context_size;
    contextParams.n_batch = g_batch_size;
    contextParams.n_ubatch = g_batch_size;
    contextParams.n_threads = std::clamp(threads, 1, 12);
    contextParams.n_threads_batch = std::clamp(threads, 1, 12);
    contextParams.no_perf = true;
    g_context = llama_init_from_model(g_model, contextParams);
    if (g_context == nullptr) {
        unloadLocked();
        return throwError(env, "Model loaded, but the inference context could not be created.");
    }
    return toJava(env, "");
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_doubleassistant_runtime_LlamaCppEngine_nativeGenerateChat(
    JNIEnv * env, jobject, jobjectArray roles, jobjectArray contents,
    jint maxTokens, jfloat temperature, jfloat topP, jint topK, jint seed
) {
    std::lock_guard<std::mutex> lock(g_mutex);
    if (g_model == nullptr || g_context == nullptr) return throwError(env, "No local model is loaded.");
    const jsize roleCount = env->GetArrayLength(roles);
    const jsize contentCount = env->GetArrayLength(contents);
    if (roleCount == 0 || roleCount != contentCount || roleCount > 64) return throwError(env, "Invalid conversation message list.");
    const int32_t outputLimit = std::clamp(maxTokens, 1, 1024);
    std::vector<std::string> roleStrings, contentStrings;
    std::vector<llama_chat_message> messages;
    roleStrings.reserve(static_cast<size_t>(roleCount));
    contentStrings.reserve(static_cast<size_t>(roleCount));
    messages.reserve(static_cast<size_t>(roleCount));
    for (jsize i = 0; i < roleCount; ++i) {
        auto role = static_cast<jstring>(env->GetObjectArrayElement(roles, i));
        auto content = static_cast<jstring>(env->GetObjectArrayElement(contents, i));
        roleStrings.push_back(fromJava(env, role));
        contentStrings.push_back(fromJava(env, content));
        if (role != nullptr) env->DeleteLocalRef(role);
        if (content != nullptr) env->DeleteLocalRef(content);
        if (roleStrings.back().empty() || contentStrings.back().size() > 32 * 1024) return throwError(env, "Conversation contains an invalid role or oversized message.");
    }
    for (size_t i = 0; i < roleStrings.size(); ++i) messages.push_back({roleStrings[i].c_str(), contentStrings[i].c_str()});
    const char * chatTemplate = llama_model_chat_template(g_model, nullptr);
    if (chatTemplate == nullptr) return throwError(env, "The selected model does not provide a supported chat template.");
    size_t totalChars = 0;
    for (const auto & item : contentStrings) totalChars += item.size();
    if (totalChars > 256 * 1024) return throwError(env, "Conversation is too long for the current context policy.");
    std::vector<char> promptBuffer(std::max<size_t>(4096, totalChars * 2 + 4096));
    int32_t promptBytes = llama_chat_apply_template(chatTemplate, messages.data(), messages.size(), true, promptBuffer.data(), static_cast<int32_t>(promptBuffer.size()));
    if (promptBytes < 0) return throwError(env, "The model chat template could not format this conversation.");
    if (static_cast<size_t>(promptBytes) > promptBuffer.size()) {
        promptBuffer.resize(static_cast<size_t>(promptBytes) + 1);
        promptBytes = llama_chat_apply_template(chatTemplate, messages.data(), messages.size(), true, promptBuffer.data(), static_cast<int32_t>(promptBuffer.size()));
        if (promptBytes < 0 || static_cast<size_t>(promptBytes) > promptBuffer.size()) return throwError(env, "The formatted prompt exceeds the supported size.");
    }
    const std::string prompt(promptBuffer.data(), static_cast<size_t>(promptBytes));
    const llama_vocab * vocab = llama_model_get_vocab(g_model);
    const int32_t tokenCapacity = -llama_tokenize(vocab, prompt.c_str(), static_cast<int32_t>(prompt.size()), nullptr, 0, true, true);
    if (tokenCapacity <= 0 || tokenCapacity > static_cast<int32_t>(g_context_size)) return throwError(env, "The prompt exceeds the local model context window.");
    std::vector<llama_token> promptTokens(static_cast<size_t>(tokenCapacity));
    const int32_t tokenCount = llama_tokenize(vocab, prompt.c_str(), static_cast<int32_t>(prompt.size()), promptTokens.data(), tokenCapacity, true, true);
    if (tokenCount < 0) return throwError(env, "Prompt tokenization failed.");
    if (tokenCount + outputLimit > static_cast<int32_t>(g_context_size)) return throwError(env, "Conversation plus response is larger than the configured context.");

    g_cancel.store(false);
    llama_memory_clear(llama_get_memory(g_context), true);
    llama_batch_ext * batch = llama_batch_ext_init(g_context);
    if (batch == nullptr) return throwError(env, "Could not allocate an inference batch.");
    std::string output;
    bool failed = false;
    int32_t failureCode = 0;
    for (int32_t offset = 0; offset < tokenCount && !g_cancel.load(); offset += static_cast<int32_t>(g_batch_size)) {
        const int32_t count = std::min<int32_t>(static_cast<int32_t>(g_batch_size), tokenCount - offset);
        if (!setBatch(batch, promptTokens.data() + offset, count, offset)) { failed = true; failureCode = -100; break; }
        const int32_t result = llama_process(g_context, LLAMA_PROCESS_TYPE_DECODE, batch);
        if (result != 0) { failed = true; failureCode = result; break; }
    }
    llama_sampler * sampler = nullptr;
    if (!failed && !g_cancel.load()) {
        sampler = llama_sampler_chain_init(llama_sampler_chain_default_params());
        if (temperature <= 0.0f) {
            llama_sampler_chain_add(sampler, llama_sampler_init_greedy());
        } else {
            llama_sampler_chain_add(sampler, llama_sampler_init_top_k(std::clamp(topK, 1, 100)));
            llama_sampler_chain_add(sampler, llama_sampler_init_top_p(std::clamp(topP, 0.05f, 1.0f), 1));
            llama_sampler_chain_add(sampler, llama_sampler_init_temp(std::clamp(temperature, 0.05f, 2.0f)));
            llama_sampler_chain_add(sampler, llama_sampler_init_dist(static_cast<uint32_t>(seed)));
        }
        for (int32_t i = 0; i < outputLimit && !g_cancel.load(); ++i) {
            const llama_token token = llama_sampler_sample(sampler, g_context, -1);
            if (llama_vocab_is_eog(vocab, token)) break;
            output += tokenPiece(vocab, token);
            if (i + 1 < outputLimit) {
                if (!setBatch(batch, &token, 1, tokenCount + i)) { failed = true; failureCode = -101; break; }
                const int32_t result = llama_process(g_context, LLAMA_PROCESS_TYPE_DECODE, batch);
                if (result != 0) { failed = true; failureCode = result; break; }
            }
        }
    }
    if (sampler != nullptr) llama_sampler_free(sampler);
    llama_batch_ext_free(batch);
    if (failed) return throwError(env, "Local inference failed (code " + std::to_string(failureCode) + ").");
    return toJava(env, output);
}

extern "C" JNIEXPORT void JNICALL
Java_com_doubleassistant_runtime_LlamaCppEngine_nativeCancel(JNIEnv *, jobject) { g_cancel.store(true); }

extern "C" JNIEXPORT void JNICALL
Java_com_doubleassistant_runtime_LlamaCppEngine_nativeUnload(JNIEnv *, jobject) {
    std::lock_guard<std::mutex> lock(g_mutex);
    g_cancel.store(true);
    unloadLocked();
}


