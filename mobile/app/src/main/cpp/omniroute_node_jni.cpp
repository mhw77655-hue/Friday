#include <jni.h>
#include <node.h>

#include <android/log.h>
#include <cstdlib>
#include <cstring>
#include <string>
#include <vector>
#include <unistd.h>

namespace {
constexpr const char* kTag = "FridayOmniRouteNode";

std::string fromJava(JNIEnv* env, jstring value) {
    if (value == nullptr) return {};
    const char* chars = env->GetStringUTFChars(value, nullptr);
    if (chars == nullptr) return {};
    std::string result(chars);
    env->ReleaseStringUTFChars(value, chars);
    return result;
}
}  // namespace

extern "C" JNIEXPORT jint JNICALL
Java_ai_friday_assistant_runtime_OmniRouteNodeRuntime_startNode(
    JNIEnv* env,
    jclass /* declaring class */,
    jobjectArray arguments,
    jobjectArray environmentKeys,
    jobjectArray environmentValues,
    jstring workingDirectory) {
    if (arguments == nullptr || environmentKeys == nullptr ||
        environmentValues == nullptr ||
        env->GetArrayLength(environmentKeys) != env->GetArrayLength(environmentValues)) {
        __android_log_print(ANDROID_LOG_ERROR, kTag, "Invalid Node runtime arguments");
        return 64;
    }

    const jsize argumentCount = env->GetArrayLength(arguments);
    if (argumentCount < 1) {
        __android_log_print(ANDROID_LOG_ERROR, kTag, "Node entry point is missing");
        return 64;
    }

    const jsize environmentCount = env->GetArrayLength(environmentKeys);
    for (jsize i = 0; i < environmentCount; ++i) {
        auto keyObject = static_cast<jstring>(env->GetObjectArrayElement(environmentKeys, i));
        auto valueObject = static_cast<jstring>(env->GetObjectArrayElement(environmentValues, i));
        const std::string key = fromJava(env, keyObject);
        const std::string value = fromJava(env, valueObject);
        if (key.empty() || key.find('=') != std::string::npos) {
            if (keyObject) env->DeleteLocalRef(keyObject);
            if (valueObject) env->DeleteLocalRef(valueObject);
            return 64;
        }
        if (setenv(key.c_str(), value.c_str(), 1) != 0) {
            __android_log_print(ANDROID_LOG_ERROR, kTag, "Unable to set runtime environment");
            if (keyObject) env->DeleteLocalRef(keyObject);
            if (valueObject) env->DeleteLocalRef(valueObject);
            return 70;
        }
        if (keyObject) env->DeleteLocalRef(keyObject);
        if (valueObject) env->DeleteLocalRef(valueObject);
    }

    const std::string cwd = fromJava(env, workingDirectory);
    if (cwd.empty() || chdir(cwd.c_str()) != 0) {
        __android_log_print(ANDROID_LOG_ERROR, kTag, "Unable to enter Friday-owned runtime directory");
        return 72;
    }

    std::vector<std::string> args;
    args.reserve(static_cast<size_t>(argumentCount));
    size_t bytesRequired = 0;
    for (jsize i = 0; i < argumentCount; ++i) {
        auto item = static_cast<jstring>(env->GetObjectArrayElement(arguments, i));
        args.push_back(fromJava(env, item));
        if (item) env->DeleteLocalRef(item);
        bytesRequired += args.back().size() + 1;
    }

    std::vector<char> argumentStorage(bytesRequired, '\0');
    std::vector<char*> argv;
    argv.reserve(static_cast<size_t>(argumentCount) + 1);
    size_t offset = 0;
    for (const auto& argument : args) {
        char* target = argumentStorage.data() + offset;
        std::memcpy(target, argument.c_str(), argument.size() + 1);
        argv.push_back(target);
        offset += argument.size() + 1;
    }
    argv.push_back(nullptr);

    __android_log_print(ANDROID_LOG_INFO, kTag, "Starting Friday-owned embedded Node runtime");
    const int exitCode = node::Start(argumentCount, argv.data());
    __android_log_print(ANDROID_LOG_WARN, kTag, "Embedded Node runtime exited with code %d", exitCode);
    return exitCode;
}
