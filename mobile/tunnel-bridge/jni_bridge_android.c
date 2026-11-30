#include <jni.h>
#include <stdlib.h>

extern int FridayTunnelStart(char *tunnel_id, char *api_key, char *organization_id, char *source_revision, char *snapshot_path);
extern int FridayTunnelStatus(void);
extern char *FridayTunnelLastError(void);
extern void FridayTunnelFreeString(char *value);
extern int FridayTunnelStop(void);

JNIEXPORT jint JNICALL
Java_ai_friday_assistant_tunnel_TunnelNative_nativeStart(
    JNIEnv *env,
    jobject instance,
    jstring tunnel_id,
    jstring api_key,
    jstring organization_id,
    jstring source_revision,
    jstring snapshot_path
) {
    (void)instance;
    if (tunnel_id == NULL || api_key == NULL || organization_id == NULL || source_revision == NULL || snapshot_path == NULL) return 1;

    const char *tunnel_id_utf = (*env)->GetStringUTFChars(env, tunnel_id, NULL);
    const char *api_key_utf = (*env)->GetStringUTFChars(env, api_key, NULL);
    const char *organization_utf = (*env)->GetStringUTFChars(env, organization_id, NULL);
    const char *revision_utf = (*env)->GetStringUTFChars(env, source_revision, NULL);
    const char *snapshot_path_utf = (*env)->GetStringUTFChars(env, snapshot_path, NULL);
    if (tunnel_id_utf == NULL || api_key_utf == NULL || organization_utf == NULL || revision_utf == NULL || snapshot_path_utf == NULL) {
        if (tunnel_id_utf != NULL) (*env)->ReleaseStringUTFChars(env, tunnel_id, tunnel_id_utf);
        if (api_key_utf != NULL) (*env)->ReleaseStringUTFChars(env, api_key, api_key_utf);
        if (organization_utf != NULL) (*env)->ReleaseStringUTFChars(env, organization_id, organization_utf);
        if (revision_utf != NULL) (*env)->ReleaseStringUTFChars(env, source_revision, revision_utf);
        if (snapshot_path_utf != NULL) (*env)->ReleaseStringUTFChars(env, snapshot_path, snapshot_path_utf);
        return 1;
    }

    int result = FridayTunnelStart(
        (char *)tunnel_id_utf,
        (char *)api_key_utf,
        (char *)organization_utf,
        (char *)revision_utf,
        (char *)snapshot_path_utf
    );

    (*env)->ReleaseStringUTFChars(env, tunnel_id, tunnel_id_utf);
    (*env)->ReleaseStringUTFChars(env, api_key, api_key_utf);
    (*env)->ReleaseStringUTFChars(env, organization_id, organization_utf);
    (*env)->ReleaseStringUTFChars(env, source_revision, revision_utf);
    (*env)->ReleaseStringUTFChars(env, snapshot_path, snapshot_path_utf);
    return (jint)result;
}

JNIEXPORT jint JNICALL
Java_ai_friday_assistant_tunnel_TunnelNative_nativeStatus(JNIEnv *env, jobject instance) {
    (void)env;
    (void)instance;
    return (jint)FridayTunnelStatus();
}

JNIEXPORT jstring JNICALL
Java_ai_friday_assistant_tunnel_TunnelNative_nativeLastError(JNIEnv *env, jobject instance) {
    (void)instance;
    char *value = FridayTunnelLastError();
    if (value == NULL) return (*env)->NewStringUTF(env, "");
    jstring result = (*env)->NewStringUTF(env, value);
    FridayTunnelFreeString(value);
    return result;
}

JNIEXPORT jint JNICALL
Java_ai_friday_assistant_tunnel_TunnelNative_nativeStop(JNIEnv *env, jobject instance) {
    (void)env;
    (void)instance;
    return (jint)FridayTunnelStop();
}
