#include <jni.h>
#include <string>
#include "shahmat_uci_session.h"

extern "C" {

JNIEXPORT jlong JNICALL
Java_com_shahmat_chess_engine_NativeStockfishBridge_nativeCreateSession(
        JNIEnv* env,
        jobject /* thiz */,
        jstring nnueDirJ) {
    const char* rawDir = nnueDirJ ? env->GetStringUTFChars(nnueDirJ, nullptr) : "";
    std::string dirStr(rawDir ? rawDir : "");
    if (nnueDirJ && rawDir) {
        env->ReleaseStringUTFChars(nnueDirJ, rawDir);
    }
    auto* session = new shahmat::ShahmatUciSession(dirStr);
    return reinterpret_cast<jlong>(session);
}

JNIEXPORT void JNICALL
Java_com_shahmat_chess_engine_NativeStockfishBridge_nativeSendCommand(
        JNIEnv* env,
        jobject /* thiz */,
        jlong handle,
        jstring cmdJ) {
    if (handle == 0 || cmdJ == nullptr) return;
    auto* session = reinterpret_cast<shahmat::ShahmatUciSession*>(handle);
    const char* rawCmd = env->GetStringUTFChars(cmdJ, nullptr);
    if (rawCmd) {
        std::string cmdStr(rawCmd);
        env->ReleaseStringUTFChars(cmdJ, rawCmd);
        session->sendCommand(cmdStr);
    }
}

JNIEXPORT jstring JNICALL
Java_com_shahmat_chess_engine_NativeStockfishBridge_nativePollLine(
        JNIEnv* env,
        jobject /* thiz */,
        jlong handle,
        jint timeoutMs) {
    if (handle == 0) return env->NewStringUTF("");
    auto* session = reinterpret_cast<shahmat::ShahmatUciSession*>(handle);
    std::string line = session->pollLine(static_cast<int>(timeoutMs));
    return env->NewStringUTF(line.c_str());
}

JNIEXPORT void JNICALL
Java_com_shahmat_chess_engine_NativeStockfishBridge_nativeStopSearch(
        JNIEnv* /* env */,
        jobject /* thiz */,
        jlong handle) {
    if (handle == 0) return;
    auto* session = reinterpret_cast<shahmat::ShahmatUciSession*>(handle);
    session->stopSearch();
}

JNIEXPORT void JNICALL
Java_com_shahmat_chess_engine_NativeStockfishBridge_nativeDestroySession(
        JNIEnv* /* env */,
        jobject /* thiz */,
        jlong handle) {
    if (handle == 0) return;
    auto* session = reinterpret_cast<shahmat::ShahmatUciSession*>(handle);
    session->shutdown();
    delete session;
}

} // extern "C"
