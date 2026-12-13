#include <jni.h>
#include <android/log.h>

#include <cerrno>
#include <cstdlib>
#include <cstring>
#include <memory>
#include <string>
#include <vector>
#include <unistd.h>

namespace node {
extern int Start(int argc, char *argv[]);
}

namespace {
constexpr const char *TAG = "FridayOmniRouteNode";

std::string fromJavaString(JNIEnv *env, jstring value) {
    if (value == nullptr) return {};
    const char *chars = env->GetStringUTFChars(value, nullptr);
    if (chars == nullptr) return {};
    std::string result(chars);
    env->ReleaseStringUTFChars(value, chars);
    return result;
}

bool setEnvironment(const char *name, const std::string &value) {
    if (value.empty()) return false;
    if (setenv(name, value.c_str(), 1) == 0) return true;
    __android_log_print(ANDROID_LOG_ERROR, TAG, "setenv(%s) failed: %s", name, strerror(errno));
    return false;
}
}

extern "C"
JNIEXPORT jint JNICALL
Java_ai_friday_assistant_omniroute_OmniRouteNodeRunner_startNodeNative(
        JNIEnv *env,
        jobject /* this */,
        jobjectArray arguments,
        jstring homeDirectory,
        jstring temporaryDirectory,
        jstring dataDirectory,
        jstring compileCacheDirectory,
        jstring workingDirectory) {

    if (arguments == nullptr) {
        __android_log_write(ANDROID_LOG_ERROR, TAG, "Node arguments are missing.");
        return 64;
    }

    const std::string home = fromJavaString(env, homeDirectory);
    const std::string temporary = fromJavaString(env, temporaryDirectory);
    const std::string data = fromJavaString(env, dataDirectory);
    const std::string compileCache = fromJavaString(env, compileCacheDirectory);
    const std::string working = fromJavaString(env, workingDirectory);

    // Node reads these before initializing libuv, V8, TLS and its module loader.
    // Every writable path is owned by Friday's private Android sandbox.
    if (!setEnvironment("HOME", home) ||
        !setEnvironment("TMPDIR", temporary) ||
        !setEnvironment("DATA_DIR", data) ||
        !setEnvironment("NODE_PATH", working + "/node_modules") ||
        !setEnvironment("NODE_COMPILE_CACHE", compileCache) ||
        !setEnvironment("NODE_COMPILE_CACHE_PORTABLE", "1") ||
        !setEnvironment("UV_THREADPOOL_SIZE", "2") ||
        !setEnvironment("NODE_ENV", "production") ||
        !setEnvironment("HOSTNAME", "127.0.0.1") ||
        !setEnvironment("OMNIROUTE_HOSTNAME", "127.0.0.1") ||
        !setEnvironment("APP_BIND_HOST", "127.0.0.1") ||
        !setEnvironment("API_HOST", "127.0.0.1") ||
        !setEnvironment("LIVE_WS_HOST", "127.0.0.1") ||
        !setEnvironment("PORT", "20128") ||
        !setEnvironment("OMNIROUTE_PORT", "20128") ||
        !setEnvironment("API_PORT", "20128") ||
        !setEnvironment("DASHBOARD_PORT", "20128") ||
        !setEnvironment("LIVE_WS_PORT", "20132") ||
        !setEnvironment("NEXT_TELEMETRY_DISABLED", "1")) {
        __android_log_write(ANDROID_LOG_ERROR, TAG, "Could not establish Friday-owned Node environment.");
        return 70;
    }

    if (chdir(working.c_str()) != 0) {
        __android_log_print(ANDROID_LOG_ERROR, TAG, "chdir(%s) failed: %s", working.c_str(), strerror(errno));
        return 72;
    }

    const jsize argc = env->GetArrayLength(arguments);
    if (argc <= 0) {
        __android_log_write(ANDROID_LOG_ERROR, TAG, "Node argument vector is empty.");
        return 64;
    }

    // Node/libuv expects argv strings to live in one contiguous allocation.
    // Do not pass pointers into independent std::string allocations.
    std::vector<std::string> argumentStorage;
    argumentStorage.reserve(static_cast<size_t>(argc));
    size_t bufferSize = 0;
    for (jsize index = 0; index < argc; ++index) {
        auto value = static_cast<jstring>(env->GetObjectArrayElement(arguments, index));
        if (value == nullptr) return 64;
        argumentStorage.push_back(fromJavaString(env, value));
        env->DeleteLocalRef(value);
        bufferSize += argumentStorage.back().size() + 1;
    }

    auto argumentBuffer = std::make_unique<char[]>(bufferSize);
    std::vector<char *> argv;
    argv.reserve(static_cast<size_t>(argc));
    char *cursor = argumentBuffer.get();
    for (const auto &argument : argumentStorage) {
        const size_t length = argument.size();
        std::memcpy(cursor, argument.c_str(), length + 1);
        argv.push_back(cursor);
        cursor += length + 1;
    }

    __android_log_print(
        ANDROID_LOG_INFO,
        TAG,
        "Starting embedded Node with %d arguments in Friday's isolated runtime process.",
        static_cast<int>(argc)
    );
    return static_cast<jint>(node::Start(static_cast<int>(argc), argv.data()));
}
