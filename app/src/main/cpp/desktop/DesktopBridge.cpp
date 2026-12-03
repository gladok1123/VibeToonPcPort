#include <jni.h>

extern "C" JNIEXPORT jint JNICALL
Java_com_vibetoon_desktop_NativeSmoke_ping(JNIEnv*, jobject) {
    return 2026;
}
