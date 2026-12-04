// HWND subclass and POINTER APIs run on the HWND owner thread. No GL work here.
#include <windows.h>
#include <commctrl.h>
#include <jawt.h>
#include <jawt_md.h>
#include <jni.h>
#include <atomic>
#include <cstdio>
#include <mutex>
#include <memory>
#include <unordered_map>
#include "desktop/PointerPolicy.h"

namespace {
struct Adapter {
    HWND hwnd; JavaVM* vm; jobject receiver; jmethodID eventMethod; jmethodID statusMethod;
    HHOOK hook = nullptr, destroyHook = nullptr; uintptr_t cookie = 0; bool installed = false;
    UINT32 active = 0; bool hasActive = false; int kind = 0, eraser = 0;
    float x = 0, y = 0, pressure = 1, tiltX = 0, tiltY = 0;
};
std::mutex mutex;
std::unordered_map<HWND, std::shared_ptr<Adapter>> adapters;
constexpr wchar_t kOwnerProperty[] = L"VibeToon.PointerAdapter.Cookie.v1";
std::atomic<uintptr_t> nextCookie{1};
UINT controlMessage() { static UINT msg = RegisterWindowMessageW(L"VibeToon.PointerAdapter.Control.v1"); return msg; }

struct Env {
    JavaVM* vm; JNIEnv* env = nullptr; bool attached = false;
    explicit Env(JavaVM* v) : vm(v) {
        if (vm->GetEnv(reinterpret_cast<void**>(&env), JNI_VERSION_1_6) == JNI_EDETACHED)
            attached = vm->AttachCurrentThread(reinterpret_cast<void**>(&env), nullptr) == JNI_OK;
    }
    ~Env() { if (attached) vm->DetachCurrentThread(); }
};
void status(Adapter* a, bool ok) {
    if (!a->receiver) return;
    Env e(a->vm); if (!e.env) return;
    e.env->CallVoidMethod(a->receiver, a->statusMethod, ok ? JNI_TRUE : JNI_FALSE);
    if (e.env->ExceptionCheck()) e.env->ExceptionClear();
}
void emit(Adapter* a, int phase) {
    if (!a->receiver) return;
    Env e(a->vm); if (!e.env) return;
    e.env->CallVoidMethod(a->receiver, a->eventMethod, phase, static_cast<jint>(a->active), a->kind, a->eraser,
        a->x, a->y, a->pressure, a->tiltX, a->tiltY);
    if (e.env->ExceptionCheck()) e.env->ExceptionClear();
}
void destroy(const std::shared_ptr<Adapter>& a) {
    {
        std::lock_guard<std::mutex> lock(mutex);
        auto i = adapters.find(a->hwnd);
        if (i == adapters.end() || i->second != a) return;
        adapters.erase(i);
    }
    if (GetPropW(a->hwnd, kOwnerProperty) == reinterpret_cast<HANDLE>(a->cookie)) RemovePropW(a->hwnd, kOwnerProperty);
    if (a->hook) { UnhookWindowsHookEx(a->hook); a->hook = nullptr; }
    if (a->destroyHook) { UnhookWindowsHookEx(a->destroyHook); a->destroyHook = nullptr; }
    Env e(a->vm); if (e.env && a->receiver) e.env->DeleteGlobalRef(a->receiver);
    a->receiver = nullptr;
}
LRESULT CALLBACK subclass(HWND hwnd, UINT msg, WPARAM wp, LPARAM lp, UINT_PTR id, DWORD_PTR data) {
    std::shared_ptr<Adapter> a;
    { std::lock_guard<std::mutex> lock(mutex); auto it = adapters.find(hwnd);
      if (it != adapters.end() && it->second.get() == reinterpret_cast<Adapter*>(data)) a = it->second; }
    if (!a) return DefSubclassProc(hwnd, msg, wp, lp);
    if (msg == controlMessage() && wp == 2 && static_cast<uintptr_t>(lp) == a->cookie) {
        if (a->hasActive) { emit(a.get(), 3); a->hasActive = false; }
        RemoveWindowSubclass(hwnd, subclass, id);
        LRESULT result = DefSubclassProc(hwnd, msg, wp, lp); status(a.get(), false); destroy(a); return result;
    }
    if (msg == controlMessage() && wp == 3 && static_cast<uintptr_t>(lp) == a->cookie) {
        // Reentrant delivery on owner thread: PostMessage cannot post restricted pointer messages.
        SendMessageW(hwnd, WM_POINTERDOWN, 0, 0);
        status(a.get(), true); return 0;
    }
    if (msg == WM_NCDESTROY) {
        if (a->hasActive) { emit(a.get(), 3); a->hasActive = false; }
        RemoveWindowSubclass(hwnd, subclass, id);
        LRESULT result = DefSubclassProc(hwnd, msg, wp, lp); destroy(a); return result;
    }
    if (msg >= WM_MOUSEFIRST && msg <= WM_MOUSELAST && vt::pointer::promotedMouse(static_cast<uintptr_t>(GetMessageExtraInfo()))) return 0;
    if (msg == WM_POINTERDOWN || msg == WM_POINTERUPDATE || msg == WM_POINTERUP || msg == WM_POINTERCAPTURECHANGED) {
        const UINT32 pid = GET_POINTERID_WPARAM(wp);
        if (msg == WM_POINTERCAPTURECHANGED) {
            if (a->hasActive && a->active == pid) { emit(a.get(), 3); a->hasActive = false; return 0; }
            return DefSubclassProc(hwnd, msg, wp, lp);
        }
        POINTER_INPUT_TYPE type; POINTER_INFO info{};
        if (!GetPointerType(pid, &type) || !GetPointerInfo(pid, &info)) {
            if (a->hasActive && a->active == pid) { emit(a.get(), 3); a->hasActive = false; return 0; }
            return DefSubclassProc(hwnd, msg, wp, lp);
        }
        // Mouse stays on the AWT mouse path. Touch and pen take the pointer path.
        if (type != PT_PEN && type != PT_TOUCH) return DefSubclassProc(hwnd, msg, wp, lp);
        if (msg == WM_POINTERDOWN) {
            if (a->hasActive) return 0;
            a->active = pid; a->hasActive = true; a->kind = type == PT_PEN ? 0 : 2; a->eraser = 0;
        } else if (!a->hasActive || a->active != pid) return 0;
        POINT p = info.ptPixelLocation; RECT rect{};
        if (!ScreenToClient(hwnd, &p) || !GetClientRect(hwnd, &rect) || rect.right <= 0 || rect.bottom <= 0) {
            emit(a.get(), 3); a->hasActive = false; return 0;
        }
        a->x = static_cast<float>(p.x) / rect.right; a->y = static_cast<float>(p.y) / rect.bottom;
        a->pressure = 1.f; a->tiltX = a->tiltY = 0.f;
        if (type == PT_PEN) {
            POINTER_PEN_INFO pen{};
            if (!GetPointerPenInfo(pid, &pen)) { emit(a.get(), 3); a->hasActive = false; return 0; }
            a->pressure = vt::pointer::pressure((pen.penMask & PEN_MASK_PRESSURE) != 0, pen.pressure);
            a->tiltX = vt::pointer::tilt((pen.penMask & PEN_MASK_TILT_X) != 0, pen.tiltX);
            a->tiltY = vt::pointer::tilt((pen.penMask & PEN_MASK_TILT_Y) != 0, pen.tiltY);
            if (msg == WM_POINTERDOWN) a->eraser = vt::pointer::eraser(pen.penFlags) ? 1 : 0;
        }
        const bool cancel = (info.pointerFlags & POINTER_FLAG_CANCELED) != 0;
        const int phase = cancel ? 3 : msg == WM_POINTERDOWN ? 0 : msg == WM_POINTERUP ? 2 : 1;
        emit(a.get(), phase);
        if (phase == 2 || phase == 3) a->hasActive = false;
        return 0;
    }
    return DefSubclassProc(hwnd, msg, wp, lp);
}
LRESULT CALLBACK installHook(int code, WPARAM wp, LPARAM lp) {
    if (code >= 0) {
        auto* m = reinterpret_cast<MSG*>(lp);
        std::shared_ptr<Adapter> a;
        { std::lock_guard<std::mutex> lock(mutex); auto it = adapters.find(m->hwnd); if (it != adapters.end()) a = it->second; }
        if (a && !a->installed && m->message == controlMessage() && m->wParam == 1 && static_cast<uintptr_t>(m->lParam) == a->cookie) {
            const bool ok = IsWindow(a->hwnd) && GetPropW(a->hwnd, kOwnerProperty) == reinterpret_cast<HANDLE>(a->cookie) &&
                SetWindowSubclass(a->hwnd, subclass, 1, reinterpret_cast<DWORD_PTR>(a.get())) != FALSE;
            a->installed = ok;
            HHOOK h = a->hook; a->hook = nullptr; if (h) UnhookWindowsHookEx(h);
            h = a->destroyHook; a->destroyHook = nullptr; if (h) UnhookWindowsHookEx(h);
            std::fprintf(stderr, "Pointer adapter: subclass install %s (error %lu)\n", ok ? "ok" : "failed", GetLastError());
            status(a.get(), ok);
            if (!ok) destroy(a);
        }
    }
    return CallNextHookEx(nullptr, code, wp, lp);
}
// WM_NCDESTROY is usually sent rather than posted. Watch it separately while
// installation is pending so a disappearing Canvas cannot strand the hook/ref.
LRESULT CALLBACK pendingDestroyHook(int code, WPARAM wp, LPARAM lp) {
    if (code >= 0) {
        auto* m = reinterpret_cast<CWPSTRUCT*>(lp);
        if (m->message == WM_NCDESTROY) {
            std::shared_ptr<Adapter> a;
            { std::lock_guard<std::mutex> lock(mutex); auto it = adapters.find(m->hwnd); if (it != adapters.end()) a = it->second; }
            if (a && !a->installed) { status(a.get(), false); destroy(a); }
        }
    }
    return CallNextHookEx(nullptr, code, wp, lp);
}
void fail(JNIEnv* env, const char* text) {
    jclass cls = env->FindClass("java/lang/IllegalStateException"); if (cls) env->ThrowNew(cls, text);
}
}

extern "C" JNIEXPORT jlong JNICALL Java_com_vibetoon_desktop_NativeSmoke_installPointerAdapter(JNIEnv* env, jobject, jobject component, jobject receiver) {
    JAWT awt{}; awt.version = JAWT_VERSION_1_4;
    if (!JAWT_GetAWT(env, &awt)) { fail(env, "JAWT unavailable"); return 0; }
    JAWT_DrawingSurface* surface = awt.GetDrawingSurface(env, component);
    if (!surface) { fail(env, "No heavyweight drawing surface"); return 0; }
    struct SurfaceGuard {
        JAWT* awt; JAWT_DrawingSurface* surface; bool locked = false;
        ~SurfaceGuard() { if (locked) surface->Unlock(surface); awt->FreeDrawingSurface(surface); }
    } guard{&awt, surface};
    HWND hwnd = nullptr;
    guard.locked = !(surface->Lock(surface) & JAWT_LOCK_ERROR);
    if (guard.locked) {
        JAWT_DrawingSurfaceInfo* info = surface->GetDrawingSurfaceInfo(surface);
        if (info) { hwnd = static_cast<JAWT_Win32DrawingSurfaceInfo*>(info->platformInfo)->hwnd; surface->FreeDrawingSurfaceInfo(info); }
    }
    if (!hwnd || !IsWindow(hwnd) || !controlMessage()) { fail(env, "No valid canvas HWND"); return 0; }
    jclass cls = env->GetObjectClass(receiver);
    jmethodID event = env->GetMethodID(cls, "onNativePointer", "(IIIIFFFFF)V");
    jmethodID result = env->GetMethodID(cls, "onNativePointerStatus", "(Z)V");
    env->DeleteLocalRef(cls);
    if (!event || !result) return 0;
    auto a = std::make_shared<Adapter>(); a->hwnd = hwnd; a->eventMethod = event; a->statusMethod = result;
    env->GetJavaVM(&a->vm); a->receiver = env->NewGlobalRef(receiver); a->cookie = nextCookie.fetch_add(1);
    if (!a->receiver) return 0;
    const uintptr_t cookie = a->cookie;
    DWORD thread = 0; bool scheduled = false, duplicate = false;
    {
        // Do not let either hook free a until setup has finished.
        std::lock_guard<std::mutex> lock(mutex);
        if (adapters.count(hwnd) || GetPropW(hwnd, kOwnerProperty)) duplicate = true;
        else if (IsWindow(hwnd) && SetPropW(hwnd, kOwnerProperty, reinterpret_cast<HANDLE>(cookie))) {
            adapters[hwnd] = a;
            thread = GetWindowThreadProcessId(hwnd, nullptr);
            if (thread) {
                a->hook = SetWindowsHookExW(WH_GETMESSAGE, installHook, nullptr, thread);
                a->destroyHook = SetWindowsHookExW(WH_CALLWNDPROC, pendingDestroyHook, nullptr, thread);
                scheduled = a->hook && a->destroyHook && PostMessageW(hwnd, controlMessage(), 1, static_cast<LPARAM>(cookie));
            }
            if (!scheduled) { adapters.erase(hwnd); if (GetPropW(hwnd, kOwnerProperty) == reinterpret_cast<HANDLE>(cookie)) RemovePropW(hwnd, kOwnerProperty); }
        }
    }
    if (!scheduled) {
        if (a->hook) UnhookWindowsHookEx(a->hook);
        if (a->destroyHook) UnhookWindowsHookEx(a->destroyHook);
        env->DeleteGlobalRef(a->receiver); a->receiver = nullptr;
        fail(env, duplicate ? "Pointer adapter already installed" : "Unable to schedule pointer subclass on HWND thread"); return 0;
    }
    std::fprintf(stderr, "Pointer adapter: scheduled on window thread %lu\n", thread);
    return static_cast<jlong>(cookie);
}
extern "C" JNIEXPORT void JNICALL Java_com_vibetoon_desktop_NativeSmoke_removePointerAdapter(JNIEnv*, jobject, jlong cookie) {
    std::lock_guard<std::mutex> lock(mutex);
    for (const auto& item : adapters) if (item.second->cookie == static_cast<uintptr_t>(cookie)) {
        PostMessageW(item.first, controlMessage(), 2, static_cast<LPARAM>(item.second->cookie)); return;
    }
}

// Test-only probe: dispatch a fabricated ID synchronously from the HWND thread.
// The acknowledgement proves only procedure routing, not real pen input.
extern "C" JNIEXPORT jboolean JNICALL Java_com_vibetoon_desktop_NativeSmoke_probePointerAdapter(JNIEnv*, jobject, jlong cookie) {
    std::lock_guard<std::mutex> lock(mutex);
    for (const auto& item : adapters) if (item.second->cookie == static_cast<uintptr_t>(cookie)) {
        return PostMessageW(item.first, controlMessage(), 3, static_cast<LPARAM>(item.second->cookie)) ? JNI_TRUE : JNI_FALSE;
    }
    return JNI_FALSE;
}
extern "C" JNIEXPORT jboolean JNICALL Java_com_vibetoon_desktop_NativeSmoke_pointerAdapterRegistered(JNIEnv*, jobject, jlong cookie) {
    std::lock_guard<std::mutex> lock(mutex);
    for (const auto& item : adapters) if (item.second->cookie == static_cast<uintptr_t>(cookie)) return JNI_TRUE;
    return JNI_FALSE;
}
