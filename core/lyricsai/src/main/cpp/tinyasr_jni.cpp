// JNI bridge to tinyasr (Telegram's on-device speech recognition, GPL-3.0-or-later).
// Built only when the CI has produced libtinyasr.a (see CMakeLists.txt and .github/workflows/android.yml).
#include <jni.h>
#include <sched.h>
#include <cstdint>
#include <cstdio>
#include <string>
#include <vector>

#include "tinyasr.h"
#include "tinylid.h"

static std::string g_error;

static std::string str(JNIEnv *env, jstring s) {
    const char *c = env->GetStringUTFChars(s, nullptr);
    std::string out(c ? c : "");
    if (c) env->ReleaseStringUTFChars(s, c);
    return out;
}

static std::vector<uint8_t> readFile(const std::string &path) {
    std::vector<uint8_t> data;
    FILE *f = fopen(path.c_str(), "rb");
    if (!f) return data;
    uint8_t buf[1 << 16];
    size_t n;
    while ((n = fread(buf, 1, sizeof buf, f)) > 0) data.insert(data.end(), buf, buf + n);
    fclose(f);
    return data;
}

static jstring ascii(JNIEnv *env, const std::string &in) {
    std::string out;
    for (unsigned char ch : in) out += ch < 128 ? static_cast<char>(ch) : '?';
    return env->NewStringUTF(out.c_str());
}

extern "C" {

#define FN(name) Java_com_velora_musicplayer_core_lyricsai_TinyAsrNative_##name

JNIEXPORT jlong JNICALL FN(load)(JNIEnv *env, jobject, jstring asrPath, jstring vadPath) {
    char err[512] = {0};
    tinyasr_models *m = tinyasr_load_file(str(env, asrPath).c_str(), str(env, vadPath).c_str(), err, sizeof err);
    g_error = m ? "" : err;
    return reinterpret_cast<jlong>(m);
}

JNIEXPORT jstring JNICALL FN(lastError)(JNIEnv *env, jobject) { return ascii(env, g_error); }

JNIEXPORT void JNICALL FN(free)(JNIEnv *, jobject, jlong handle) {
    tinyasr_free(reinterpret_cast<tinyasr_models *>(handle));
}

JNIEXPORT jstring JNICALL FN(langs)(JNIEnv *env, jobject, jlong handle) {
    auto *m = reinterpret_cast<tinyasr_models *>(handle);
    std::string out;
    for (uint32_t i = 0, n = tinyasr_lang_count(m); i < n; i++) {
        const char *c = tinyasr_lang(m, i);
        if (!c) continue;
        if (!out.empty()) out += ',';
        out += c;
    }
    return ascii(env, out);
}

JNIEXPORT void JNICALL FN(setThreads)(JNIEnv *, jobject, jlong handle, jint threads) {
    tinyasr_set_threads(reinterpret_cast<tinyasr_models *>(handle), threads < 1 ? 1 : static_cast<uint32_t>(threads));
}

// Pins the calling thread to the fastest cores (as recommended by tinyasr.h); returns how many, 0 if unknown.
JNIEXPORT jint JNICALL FN(pinBigCores)(JNIEnv *, jobject) {
    int cap[CPU_SETSIZE], n = 0, max = 0, big = 0;
    for (; n < CPU_SETSIZE; n++) {
        char path[80];
        snprintf(path, sizeof path, "/sys/devices/system/cpu/cpu%d/cpu_capacity", n);
        FILE *f = fopen(path, "r");
        if (f == nullptr) break;
        if (fscanf(f, "%d", &cap[n]) != 1) cap[n] = 0;
        fclose(f);
        if (cap[n] > max) max = cap[n];
    }
    cpu_set_t set;
    CPU_ZERO(&set);
    for (int i = 0; i < n; i++) {
        if (max > 0 && cap[i] * 10 >= max * 9) {
            CPU_SET(i, &set);
            big++;
        }
    }
    if (big > 0) sched_setaffinity(0, sizeof set, &set);
    return big;
}

// Spoken-language detection among comma-separated candidates; "" when there is no speech or on failure.
JNIEXPORT jstring JNICALL FN(detect)(JNIEnv *env, jobject, jstring lidPath, jstring vadPath,
                                     jfloatArray samples, jstring candidates) {
    std::vector<uint8_t> lidBytes = readFile(str(env, lidPath));
    std::vector<uint8_t> vadBytes = readFile(str(env, vadPath));
    if (lidBytes.empty()) return env->NewStringUTF("");
    TinylidModel *lid = tinylid_load(lidBytes.data(), lidBytes.size());
    if (!lid) return env->NewStringUTF("");
    if (!vadBytes.empty()) tinylid_set_vad(lid, vadBytes.data(), vadBytes.size());

    jsize n = env->GetArrayLength(samples);
    const jsize cap = 16000 * 240;  // the first four minutes are plenty
    if (n > cap) n = cap;
    std::vector<float> pcm(n);
    env->GetFloatArrayRegion(samples, 0, n, pcm.data());

    char lang[32] = {0};
    float p = 0;
    std::string cands = str(env, candidates);
    int rc = tinylid_detect(lid, pcm.data(), pcm.size(), cands.c_str(), lang, sizeof lang, &p);
    tinylid_free(lid);
    return ascii(env, rc == 1 ? std::string(lang) : std::string());
}

JNIEXPORT jlong JNICALL FN(fileNew)(JNIEnv *env, jobject, jlong handle, jstring lang, jint beam) {
    char err[512] = {0};
    tinyasr_file *f = tinyasr_file_new(reinterpret_cast<tinyasr_models *>(handle), str(env, lang).c_str(),
                                       beam < 0 ? 0 : static_cast<uint32_t>(beam), err, sizeof err);
    g_error = f ? "" : err;
    return reinterpret_cast<jlong>(f);
}

static std::string utf8(JNIEnv *env, jbyteArray bytes) {
    jsize n = env->GetArrayLength(bytes);
    std::string out(static_cast<size_t>(n), '\0');
    if (n > 0) env->GetByteArrayRegion(bytes, 0, n, reinterpret_cast<jbyte *>(&out[0]));
    return out;
}

// Words that should be preferred while recognizing (song title, artist, known lyrics), as UTF-8 bytes.
JNIEXPORT void JNICALL FN(fileSetContext)(JNIEnv *env, jobject, jlong file, jbyteArray title, jbyteArray description,
                                          jbyteArray caption) {
    std::string t = utf8(env, title), d = utf8(env, description), c = utf8(env, caption);
    tinyasr_file_set_context(reinterpret_cast<tinyasr_file *>(file), t.c_str(), d.c_str(), c.c_str(), 0.0f);
}

JNIEXPORT void JNICALL FN(filePush)(JNIEnv *env, jobject, jlong file, jfloatArray samples, jint offset, jint count) {
    if (count <= 0) return;
    std::vector<float> pcm(count);
    env->GetFloatArrayRegion(samples, offset, count, pcm.data());
    tinyasr_file_push(reinterpret_cast<tinyasr_file *>(file), pcm.data(), pcm.size());
}

// The next ready pieces as UTF-8 JSON bytes, or null when more audio is needed.
JNIEXPORT jbyteArray JNICALL FN(fileNext)(JNIEnv *env, jobject, jlong file) {
    const char *json = tinyasr_file_next(reinterpret_cast<tinyasr_file *>(file));
    if (!json) return nullptr;
    jsize len = static_cast<jsize>(std::char_traits<char>::length(json));
    jbyteArray out = env->NewByteArray(len);
    env->SetByteArrayRegion(out, 0, len, reinterpret_cast<const jbyte *>(json));
    return out;
}

JNIEXPORT void JNICALL FN(fileFinish)(JNIEnv *, jobject, jlong file) {
    tinyasr_file_finish(reinterpret_cast<tinyasr_file *>(file));
}

JNIEXPORT jfloat JNICALL FN(fileProgress)(JNIEnv *, jobject, jlong file) {
    return tinyasr_file_progress(reinterpret_cast<tinyasr_file *>(file));
}

JNIEXPORT void JNICALL FN(fileFree)(JNIEnv *, jobject, jlong file) {
    tinyasr_file_free(reinterpret_cast<tinyasr_file *>(file));
}

}  // extern "C"
