#include <jni.h>
#include "macros.h"
#include "libpq-fe.h"

JNIEXPORT jlong JNICALL Java_pg_jni_Connection__1connect
  (JNIEnv *env, jclass jcls, jlong jptr) {
    return (jlong) PQconnectdb((char *) jptr);
}

JNIEXPORT jint JNICALL Java_pg_jni_Connection__1status
  (JNIEnv *env, jclass jcls, jlong jconn) {
    PGconn *conn = (PGconn *) jconn;
    return PQstatus(conn);
}

JNIEXPORT jstring JNICALL Java_pg_jni_Connection__1errorMessage
  (JNIEnv *env, jclass jcls, jlong jconn) {
    PGconn *conn = (PGconn *) jconn;
    char *msg = PQerrorMessage(conn);
    if (msg) {
        return JNI(env, NewStringUTF, msg);
    } else {
        return NULL;
    }
}

JNIEXPORT jlong JNICALL Java_pg_jni_Connection__1exec
  (JNIEnv *env, jclass jcls, jlong jconn, jlong jsql) {
    PGconn *conn = (PGconn *) jconn;
    return (jlong) PQexec(conn, (char *) jsql);
}

JNIEXPORT jlong JNICALL Java_pg_jni_Connection__1execPrepared
  (JNIEnv *env, jclass jcls,
   jlong jconn,
   jlong ptrName,
   jint nParams,
   jlong ptrValues,
   jlong ptrLengths,
   jlong ptrFormats,
   jint resultFormat
) {
    PGconn *conn = (PGconn *) jconn;
    return (jlong) PQexecPrepared(conn,
                                  (char *) ptrName,
                                  nParams,
                                  (char **) ptrValues,
                                  (int *) ptrLengths,
                                  (int *) ptrFormats,
                                  resultFormat
     );
}

JNIEXPORT void JNICALL Java_pg_jni_Connection__1clear
  (JNIEnv *env, jclass jcls, jlong jconn) {
    PGconn *conn = (PGconn *) jconn;
    PQfinish(conn);
}

JNIEXPORT jlong JNICALL Java_pg_jni_Connection__1prepare
  (JNIEnv *env, jclass jcls, jlong jconn, jlong ptrName, jlong ptrSql, jint nParams, jlong ptrOids) {
    PGconn *conn = (PGconn *) jconn;
    return (jlong) PQprepare(conn, (char *) ptrName, (char *) ptrSql, nParams, (Oid *) ptrOids);
}

JNIEXPORT jlong JNICALL Java_pg_jni_Connection__1describePrepared
  (JNIEnv *env, jclass jcls, jlong jconn, jlong ptrName) {
    PGconn *conn = (PGconn *) jconn;
    return (jlong) PQdescribePrepared(conn, (char *) ptrName);
}

JNIEXPORT void JNICALL Java_pg_jni_Connection__1reset
  (JNIEnv *env, jclass jcls, jlong jconn) {
    PGconn *conn = (PGconn *) jconn;
    PQreset(conn);
}

JNIEXPORT jint JNICALL Java_pg_jni_Connection__1setChunkedMode
  (JNIEnv *env, jclass jcls, jlong jconn, jint jsize) {
    PGconn *conn = (PGconn *) jconn;
    return PQsetChunkedRowsMode(conn, jsize);
}

JNIEXPORT jint JNICALL Java_pg_jni_Connection__1sendExecPrepared
  (JNIEnv *env, jclass jcls, jlong jconn, jlong ptrName, jint nParams,
   jlong ptrValues, jlong ptrLengths, jlong ptrFormats, jint resultFormat) {
    PGconn *conn = (PGconn *) jconn;
    return PQsendQueryPrepared(conn,
                               (char *) ptrName,
                               nParams,
                               (char **) ptrValues,
                               (int *) ptrLengths,
                               (int *) ptrFormats,
                               resultFormat);
}

JNIEXPORT jlong JNICALL Java_pg_jni_Connection__1getResult
  (JNIEnv *env, jclass jcls, jlong jconn) {
    PGconn *conn = (PGconn *) jconn;
    return (jlong) PQgetResult(conn);
}
