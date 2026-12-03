#include <jni.h>
#include <atomic>
#include <cstdio>
#include <string>
#include <vector>

#include "whisper.h"

static std::atomic<bool> g_abort{false};

extern "C" {

JNIEXPORT jlong JNICALL
Java_com_velora_musicplayer_core_lyricsai_WhisperNative_init(JNIEnv *env, jobject, jstring path) {
    const char *p = env->GetStringUTFChars(path, nullptr);
    struct whisper_context_params cparams = whisper_context_default_params();
    cparams.use_gpu = false;
    struct whisper_context *ctx = whisper_init_from_file_with_params(p, cparams);
    env->ReleaseStringUTFChars(path, p);
    return reinterpret_cast<jlong>(ctx);
}

JNIEXPORT void JNICALL
Java_com_velora_musicplayer_core_lyricsai_WhisperNative_free(JNIEnv *, jobject, jlong handle) {
    if (handle != 0) whisper_free(reinterpret_cast<struct whisper_context *>(handle));
}

JNIEXPORT void JNICALL
Java_com_velora_musicplayer_core_lyricsai_WhisperNative_abort(JNIEnv *, jobject) {
    g_abort.store(true);
}

/** Returns "startMs\u0001text" strings, or null when recognition failed or was aborted. */
JNIEXPORT jobjectArray JNICALL
Java_com_velora_musicplayer_core_lyricsai_WhisperNative_transcribe(
        JNIEnv *env, jobject, jlong handle, jfloatArray samples, jstring language, jint threads) {
    auto *ctx = reinterpret_cast<struct whisper_context *>(handle);
    if (ctx == nullptr) return nullptr;
    g_abort.store(false);

    jsize n = env->GetArrayLength(samples);
    jfloat *data = env->GetFloatArrayElements(samples, nullptr);
    const char *lang = env->GetStringUTFChars(language, nullptr);
    std::string langStr(lang);
    env->ReleaseStringUTFChars(language, lang);

    whisper_full_params params = whisper_full_default_params(WHISPER_SAMPLING_GREEDY);
    params.print_realtime = false;
    params.print_progress = false;
    params.print_timestamps = false;
    params.print_special = false;
    params.translate = false;
    params.language = langStr.c_str();
    params.n_threads = threads;
    params.no_context = true;
    params.token_timestamps = true;
    params.max_len = 60;
    params.split_on_word = true;
    params.abort_callback = [](void *) { return g_abort.load(); };
    params.abort_callback_user_data = nullptr;

    int rc = whisper_full(ctx, params, data, n);
    env->ReleaseFloatArrayElements(samples, data, JNI_ABORT);
    if (rc != 0 || g_abort.load()) return nullptr;

    int count = whisper_full_n_segments(ctx);
    jclass stringClass = env->FindClass("java/lang/String");
    jobjectArray result = env->NewObjectArray(count, stringClass, nullptr);
    for (int i = 0; i < count; i++) {
        long long t0 = whisper_full_get_segment_t0(ctx, i) * 10; // centiseconds -> ms
        std::string line = std::to_string(t0) + "\x01" + whisper_full_get_segment_text(ctx, i);
        env->SetObjectArrayElement(result, i, env->NewStringUTF(line.c_str()));
    }
    return result;
}

}
