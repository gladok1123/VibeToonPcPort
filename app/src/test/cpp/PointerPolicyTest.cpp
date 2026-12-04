#include "desktop/PointerPolicy.h"
#include <cassert>
int main() {
    using namespace vt::pointer;
    assert(promotedMouse(0xFF515700u)); assert(promotedMouse(0xFF515780u));
    assert(!promotedMouse(0)); assert(!promotedMouse(0xFF515600u));
    assert(pressure(true, 512) == .5f); assert(pressure(true, 2048) == 1.f); assert(pressure(false, 0) == 1.f);
    assert(tilt(true, -100) == -90.f); assert(tilt(true, 35) == 35.f); assert(tilt(false, 35) == 0.f);
    assert(eraser(2)); assert(eraser(4)); assert(!eraser(1));
}
