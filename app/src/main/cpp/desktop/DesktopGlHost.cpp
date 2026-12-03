#include "desktop/DesktopGlHost.h"
#include <EGL/eglext.h>
#include <EGL/eglext_angle.h>
#include <GLES3/gl3.h>
#include <cstdio>
#include <sstream>

namespace {
constexpr int kMaxPreviewSize = 4096;
bool validSize(int w, int h) { return w > 0 && h > 0 && w <= kMaxPreviewSize && h <= kMaxPreviewSize; }
std::string eglError(const char* what) {
    std::ostringstream out; out << what << " (EGL error 0x" << std::hex << eglGetError() << ")"; return out.str();
}
}
DesktopGlHost::DesktopGlHost() : owner_(std::this_thread::get_id()) {}
DesktopGlHost::~DesktopGlHost() { cleanup(); }
bool DesktopGlHost::onOwnerThread() const { return owner_ == std::this_thread::get_id(); }

bool DesktopGlHost::initialize(int width, int height, std::string& error) {
    if (!validSize(width, height)) { error = "invalid preview size (1..4096)"; return false; }
    auto getPlatformDisplay = reinterpret_cast<PFNEGLGETPLATFORMDISPLAYEXTPROC>(eglGetProcAddress("eglGetPlatformDisplayEXT"));
    if (!getPlatformDisplay) { error = "eglGetPlatformDisplayEXT unavailable"; return false; }
    const EGLint attrs[] = {EGL_PLATFORM_ANGLE_TYPE_ANGLE, EGL_PLATFORM_ANGLE_TYPE_D3D11_ANGLE, EGL_NONE};
    display_ = getPlatformDisplay(EGL_PLATFORM_ANGLE_ANGLE, EGL_DEFAULT_DISPLAY, attrs);
    if (display_ == EGL_NO_DISPLAY || !eglInitialize(display_, nullptr, nullptr)) { error = eglError("eglInitialize D3D11"); return false; }
    if (!eglBindAPI(EGL_OPENGL_ES_API)) { error = eglError("eglBindAPI"); return false; }
    const EGLint configAttrs[] = {EGL_SURFACE_TYPE, EGL_PBUFFER_BIT, EGL_RENDERABLE_TYPE, EGL_OPENGL_ES3_BIT,
        EGL_RED_SIZE, 8, EGL_GREEN_SIZE, 8, EGL_BLUE_SIZE, 8, EGL_ALPHA_SIZE, 8, EGL_NONE};
    EGLint count = 0;
    if (!eglChooseConfig(display_, configAttrs, &config_, 1, &count) || count != 1) { error = eglError("eglChooseConfig ES3 pbuffer"); return false; }
    const EGLint contextAttrs[] = {EGL_CONTEXT_CLIENT_VERSION, 3, EGL_NONE};
    context_ = eglCreateContext(display_, config_, EGL_NO_CONTEXT, contextAttrs);
    if (context_ == EGL_NO_CONTEXT) { error = eglError("eglCreateContext ES3"); return false; }
    if (!resize(width, height, error)) return false;
    renderer_ = std::make_unique<vt::Renderer>();
    maxTextureSize_ = renderer_->initGL();
    if (maxTextureSize_ <= 0) { error = "Renderer::initGL failed or GL_MAX_TEXTURE_SIZE <= 0"; return false; }
    rendererInitialized_ = true;
    renderer_->setViewport(width_, height_);
    // Fixed document size; viewport follows physical pixels. Fit leaves visible margins.
    renderer_->setCanvas(1024, 768);
    renderer_->setBackground(0.93f, 0.93f, 0.93f, 1.0f);
    std::fprintf(stderr, "DesktopGlHost: EGL=%s GL=%s renderer=%s maxTexture=%d\n",
        eglQueryString(display_, EGL_VERSION), glGetString(GL_VERSION), glGetString(GL_RENDERER), maxTextureSize_);
    return true;
}

bool DesktopGlHost::makeCurrent(std::string& error) {
    if (!onOwnerThread()) { error = "GL host called from wrong thread"; return false; }
    if (display_ == EGL_NO_DISPLAY || context_ == EGL_NO_CONTEXT || surface_ == EGL_NO_SURFACE ||
        !eglMakeCurrent(display_, surface_, surface_, context_)) { error = eglError("eglMakeCurrent"); return false; }
    return true;
}

bool DesktopGlHost::resize(int width, int height, std::string& error) {
    if (!onOwnerThread()) { error = "GL host called from wrong thread"; return false; }
    if (!validSize(width, height)) { error = "invalid preview size (1..4096)"; return false; }
    if (width == width_ && height == height_ && surface_ != EGL_NO_SURFACE) return makeCurrent(error);
    const EGLint attrs[] = {EGL_WIDTH, width, EGL_HEIGHT, height, EGL_NONE};
    EGLSurface next = eglCreatePbufferSurface(display_, config_, attrs);
    if (next == EGL_NO_SURFACE) { error = eglError("eglCreatePbufferSurface"); return false; }
    if (!eglMakeCurrent(display_, next, next, context_)) { error = eglError("eglMakeCurrent resized surface"); eglDestroySurface(display_, next); return false; }
    if (surface_ != EGL_NO_SURFACE) eglDestroySurface(display_, surface_);
    surface_ = next; width_ = width; height_ = height;
    if (rendererInitialized_) renderer_->setViewport(width_, height_);
    return true;
}

bool DesktopGlHost::render(std::vector<unsigned char>& pixels, bool& needsMore, std::string& error) {
    if (!rendererInitialized_ || !makeCurrent(error)) return false;
    for (int i = 0; i < 16 && glGetError() != GL_NO_ERROR; ++i) {} // Bound drain on a lost context.
    needsMore = renderer_->drawFrame(); // false means no queued uploads, not an error.
    glBindFramebuffer(GL_FRAMEBUFFER, 0);
    glBindBuffer(GL_PIXEL_PACK_BUFFER, 0);
    glPixelStorei(GL_PACK_ALIGNMENT, 4);
    pixels.resize(static_cast<size_t>(width_) * static_cast<size_t>(height_) * 4);
    glReadPixels(0, 0, width_, height_, GL_RGBA, GL_UNSIGNED_BYTE, pixels.data());
    GLenum status = glGetError();
    if (status != GL_NO_ERROR) { std::ostringstream out; out << "editor readback GL error 0x" << std::hex << status; error = out.str(); return false; }
    return true;
}

void DesktopGlHost::cleanup() {
    if (!onOwnerThread()) { std::fprintf(stderr, "DesktopGlHost: cleanup on wrong thread\n"); return; }
    if (display_ != EGL_NO_DISPLAY) {
        bool current = context_ != EGL_NO_CONTEXT && surface_ != EGL_NO_SURFACE &&
            eglMakeCurrent(display_, surface_, surface_, context_) == EGL_TRUE;
        // release also cleans partially initialized Renderer objects when a context exists.
        if (renderer_ && current) renderer_->release();
        renderer_.reset();
        eglMakeCurrent(display_, EGL_NO_SURFACE, EGL_NO_SURFACE, EGL_NO_CONTEXT);
        if (surface_ != EGL_NO_SURFACE) eglDestroySurface(display_, surface_);
        if (context_ != EGL_NO_CONTEXT) eglDestroyContext(display_, context_);
        eglTerminate(display_);
    }
    surface_ = EGL_NO_SURFACE; context_ = EGL_NO_CONTEXT; display_ = EGL_NO_DISPLAY;
}
