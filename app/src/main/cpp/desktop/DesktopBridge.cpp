#include <jni.h>
#include <cstdint>
#include <exception>
#include <memory>
#include <string>
#include <vector>
#include "desktop/DesktopGlHost.h"

namespace {
void fail(JNIEnv* env, const std::string& message) {
    jclass cls = env->FindClass("java/lang/IllegalStateException");
    if (cls) env->ThrowNew(cls, message.c_str());
}
DesktopGlHost* from(jlong handle) { return reinterpret_cast<DesktopGlHost*>(static_cast<intptr_t>(handle)); }
}
extern "C" JNIEXPORT jint JNICALL Java_com_vibetoon_desktop_NativeSmoke_ping(JNIEnv*, jobject) { return 2026; }
extern "C" JNIEXPORT jlong JNICALL Java_com_vibetoon_desktop_NativeSmoke_createHost(JNIEnv* env, jobject, jint w, jint h) {
    try {
        auto host = std::make_unique<DesktopGlHost>(); std::string error;
        if (!host->initialize(w, h, error)) { fail(env, error); return 0; }
        return static_cast<jlong>(reinterpret_cast<intptr_t>(host.release()));
    } catch (const std::exception& e) { fail(env, e.what()); return 0; }
}
extern "C" JNIEXPORT jlong JNICALL Java_com_vibetoon_desktop_NativeSmoke_createTriangleHost(JNIEnv* env, jobject, jint w, jint h) {
    try {
        auto host = std::make_unique<DesktopGlHost>(); std::string error;
        if (!host->initialize(w, h, error, true)) { fail(env, error); return 0; }
        return static_cast<jlong>(reinterpret_cast<intptr_t>(host.release()));
    } catch (const std::exception& e) { fail(env, e.what()); return 0; }
}
extern "C" JNIEXPORT void JNICALL Java_com_vibetoon_desktop_NativeSmoke_resizeHost(JNIEnv* env, jobject, jlong handle, jint w, jint h) {
    auto* host = from(handle); if (!host) { fail(env, "null host"); return; }
    std::string error; if (!host->resize(w, h, error)) fail(env, error);
}
static jintArray render(JNIEnv* env, jlong handle, bool triangle, float angle) {
    auto* host = from(handle); if (!host) { fail(env, "null host"); return nullptr; }
    try {
        std::vector<unsigned char> rgba; bool needsMore = false; std::string error;
        if (!(triangle ? host->renderTriangle(rgba, angle, error) : host->render(rgba, needsMore, error))) { fail(env, error); return nullptr; }
        const int w = host->width(), h = host->height();
        std::vector<jint> argb(static_cast<size_t>(w) * h + 1);
        argb.back() = needsMore ? 1 : 0;
        for (int y = 0; y < h; ++y) for (int x = 0; x < w; ++x) {
            const size_t src = (static_cast<size_t>(h - 1 - y) * w + x) * 4;
            // The preview is opaque; preserve GL's channel order and flip bottom-up rows.
            const uint32_t color = (static_cast<uint32_t>(rgba[src + 3]) << 24) |
                (static_cast<uint32_t>(rgba[src]) << 16) | (static_cast<uint32_t>(rgba[src + 1]) << 8) | rgba[src + 2];
            argb[static_cast<size_t>(y) * w + x] = static_cast<jint>(color);
        }
        jintArray out = env->NewIntArray(static_cast<jsize>(argb.size()));
        if (out) env->SetIntArrayRegion(out, 0, static_cast<jsize>(argb.size()), argb.data());
        return out;
    } catch (const std::exception& e) { fail(env, e.what()); return nullptr; }
}
extern "C" JNIEXPORT jintArray JNICALL Java_com_vibetoon_desktop_NativeSmoke_renderHost(JNIEnv* env, jobject, jlong handle) {
    return render(env, handle, false, 0.f);
}
extern "C" JNIEXPORT jintArray JNICALL Java_com_vibetoon_desktop_NativeSmoke_renderTriangleHost(JNIEnv* env, jobject, jlong handle, jfloat angle) {
    return render(env, handle, true, angle);
}
extern "C" JNIEXPORT void JNICALL Java_com_vibetoon_desktop_NativeSmoke_closeHost(JNIEnv* env, jobject, jlong handle) {
    auto* host = from(handle); if (!host) return;
    if (!host->onOwnerThread()) { fail(env, "GL host must close on its owning thread"); return; }
    delete host;
}
