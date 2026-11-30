#include <jni.h>
#include <string>
#include <android/log.h>

#define LOG_TAG "JarooLlama"
#define LOGD(...) __android_log_print(ANDROID_LOG_DEBUG, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

extern "C" {

JNIEXPORT jboolean JNICALL
Java_ir_jaroo_ai_LlamaCppEngine_nativeInit(JNIEnv *env, jobject thiz, jstring model_path) {
    const char *path = env->GetStringUTFChars(model_path, nullptr);
    LOGD("Initializing llama.cpp with model: %s", path);
    // TODO: Actual llama.cpp initialization in Task 16
    env->ReleaseStringUTFChars(model_path, path);
    return JNI_TRUE; // Placeholder
}

JNIEXPORT void JNICALL
Java_ir_jaroo_ai_LlamaCppEngine_nativeClose(JNIEnv *env, jobject thiz) {
    LOGD("Closing llama.cpp engine");
    // TODO: Actual cleanup in Task 16
}

JNIEXPORT jstring JNICALL
Java_ir_jaroo_ai_LlamaCppEngine_nativeGenerate(JNIEnv *env, jobject thiz, jstring prompt, jint max_tokens) {
    const char *prompt_str = env->GetStringUTFChars(prompt, nullptr);
    LOGD("Generating with prompt: %s, max_tokens: %d", prompt_str, max_tokens);
    env->ReleaseStringUTFChars(prompt, prompt_str);
    // TODO: Actual generation in Task 16
    return env->NewStringUTF("[PLACEHOLDER] Generated response from llama.cpp");
}

JNIEXPORT jboolean JNICALL
Java_ir_jaroo_ai_LlamaCppEngine_nativeIsLoaded(JNIEnv *env, jobject thiz) {
    // TODO: Return actual loaded state in Task 16
    return JNI_FALSE;
}

} // extern "C"