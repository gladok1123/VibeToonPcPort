#pragma once
#include <algorithm>
#include <cstdint>

namespace vt::pointer {
// Windows promotion signature shared by pen and touch generated mouse messages.
inline bool promotedMouse(uintptr_t extra) { return (extra & 0xFFFFFF00u) == 0xFF515700u; }
inline float pressure(bool present, uint32_t value) { return present ? std::min(value, 1024u) / 1024.f : 1.f; }
inline float tilt(bool present, int value) { return present ? static_cast<float>(std::max(-90, std::min(90, value))) : 0.f; }
inline bool eraser(uint32_t flags) { return (flags & 0x00000006u) != 0; } // PEN_FLAG_INVERTED | PEN_FLAG_ERASER
}
