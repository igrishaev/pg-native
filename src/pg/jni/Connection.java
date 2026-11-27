package pg.jni;

import pg.jni.codec.Codecs;
import pg.jni.codec.ICodec;
import pg.jni.enums.CONNECTION;
import pg.jni.enums.PGRES;
import pg.jni.fold.FoldDefault;
import pg.jni.fold.IFolder;

import java.nio.ByteBuffer;
import java.util.List;

public class Connection implements AutoCloseable {

    private final static long NULL;
    static {
        Native.loadLib();
        NULL = Native.getNull();
    }

    private final Arena arena;
    private final long connPtr;
    private boolean isClosed;

    private Connection(long connPtr, Arena arena, boolean isClosed) {
        this.connPtr = connPtr;
        this.arena = arena;
        this.isClosed = isClosed;
    }

    private static native long _connect(long connStringPtr);

    private static native int _status(long connPtr);
    public int status() {
        return _status(connPtr);
    }

    protected static native String _errorMessage(long connPtr);
    public String errorMessage() {
        return _errorMessage(connPtr);
    }

    public static Connection make(String connInfo) {
        Arena arena = Arena.make(Const.ARENA_SIZE);
        long ptr = _connect(arena.charPtr(connInfo));
        if (ptr == NULL) {
            throw Err.error("connection failure (NULL result)");
        }
        Connection conn = new Connection(ptr, arena, false);
        int status = conn.status();
        if (status != CONNECTION.OK) {
            String message = conn.errorMessage();
            conn.close();
            throw Err.error("bad connection status: %s, message: %s", status, message);
        }
        return conn;
    }

    public static native void _reset(long connPtr);
    public void reset() {
        _reset(connPtr);
    }

    private static native long _exec(long conn, long cmd);

    @SuppressWarnings("unused")
    public <Acc,Fin> FoldDefault.Acc exec(String sql) {
        return exec(sql, FoldDefault.INSTANCE);
    }

    public <Acc,Fin> Fin exec(String sql, IFolder<Acc,Fin> folder) {
        arena.clear();
        long sqlPtr = arena.charPtr(sql);
        long resPtr = _exec(connPtr, sqlPtr);
        try (Result res = Result.make(resPtr, connPtr)) {
            res.checkStatus(PGRES.TUPLES_OK);
            return res.fold(folder);
        }
    }

    private native static long _prepare(long conn, long ptrName, long ptrSql, int nParams, long ptrOids);
    private native static long _describePrepared(long conn, long ptrName);

    public Statement prepare(String name, String sql) {
        long resPtr;
        arena.clear();
        long ptrName = arena.charPtr(name);
        long ptrSql = arena.charPtr(sql);

        resPtr = _prepare(connPtr, ptrName, ptrSql, 0, NULL);
        try (Result r = Result.make(resPtr, connPtr)) {
            r.checkStatus(PGRES.COMMAND_OK);
        }

        int nParams;
        int[] oids;
        resPtr = _describePrepared(connPtr, ptrName);
        try (Result r = Result.make(resPtr, connPtr)) {
            r.checkStatus(PGRES.COMMAND_OK);
            nParams = r.nParams();
            oids = new int[nParams];
            for (int i = 0; i < nParams; i++) {
                oids[i] = r.paramType(i);
            }
        }

        return new Statement(connPtr, name, sql, nParams, oids, arena);
    }

    private native static long _execPrepared(long conn, long ptrName, int nParams, long ptrValues, long ptrLengths, long ptrFormats, int resultFormat);

    @SuppressWarnings("unused")
    public FoldDefault.Acc execPrepared(Statement st) {
        return execPrepared(st, List.of(), FoldDefault.INSTANCE);
    }

    public FoldDefault.Acc execPrepared(Statement st, List<Object> params) {
        return execPrepared(st, params, FoldDefault.INSTANCE);
    }

    public <Acc,Fin> Fin execPrepared(Statement st, List<Object> params, IFolder<Acc,Fin> folder) {
        int nParams = st.nParams();
        int nParamsPassed = params.size();
        if (nParams != nParamsPassed) {
            throw Err.error("wrong parameters count, expected %s, passed %s", nParams, nParamsPassed);
        }
        int resultFormat = 1;
        int[] oids = st.oids();
        byte[][] values = new byte[nParams][];
        int[] lengths = new int[nParams];
        int[] formats = new int[nParams];
        int format;
        Object param;
        ICodec codec;
        byte[] buf;
        int len;
        int oid;
        for (int i = 0; i < nParams; i++) {
            format = 1;
            param = params.get(i);
            oid = oids[i];
            codec = Codecs.get(oid); // TODO: check
            ByteBuffer bb = codec.encodeBin(param);
            buf = bb.array();
            len = buf.length;
            formats[i] = format;
            lengths[i] = len;
            values[i] = buf;
        }
        arena.clear();
        long ptrName = arena.charPtr(st.name());
        long ptrValues = arena.charArrayPtr(values);
        long ptrLengths = arena.intArrayPtr(lengths);
        long ptrFormats = arena.intArrayPtr(formats);
        long resPtr = _execPrepared(
                connPtr,
                ptrName,
                nParams,
                ptrValues,
                ptrLengths,
                ptrFormats,
                resultFormat
        );
        try (Result res = Result.make(resPtr, connPtr)) {
            res.checkStatus(PGRES.TUPLES_OK);
            return res.fold(folder);
        }
    }

    // int PQsetSingleRowMode(PGconn *conn);
    // int PQsetChunkedRowsMode(PGconn *conn, int chunkSize);
    private static native int _setChunkedMode(long connPtr, int size);

    // PQsendQueryPrepared
    private native static int _sendExecPrepared(long conn, long ptrName, int nParams, long ptrValues, long ptrLengths, long ptrFormats, int resultFormat);

    // PGresult *PQgetResult(PGconn *conn);
    private native static long _getResult(long connPtr);

    public <Acc,Fin> Fin execPreparedChunked(Statement st, List<Object> params, IFolder<Acc,Fin> folder) {
        int nParams = st.nParams();
        int nParamsPassed = params.size();
        if (nParams != nParamsPassed) {
            throw Err.error("wrong parameters count, expected %s, passed %s", nParams, nParamsPassed);
        }
        int resultFormat = 1;
        int[] oids = st.oids();
        byte[][] values = new byte[nParams][];
        int[] lengths = new int[nParams];
        int[] formats = new int[nParams];
        int format;
        Object param;
        ICodec codec;
        byte[] buf;
        int len;
        int oid;
        for (int i = 0; i < nParams; i++) {
            format = 1;
            param = params.get(i);
            oid = oids[i];
            codec = Codecs.get(oid); // TODO: check
            ByteBuffer bb = codec.encodeBin(param);
            buf = bb.array();
            len = buf.length;
            formats[i] = format;
            lengths[i] = len;
            values[i] = buf;
        }
        arena.clear();
        long ptrName = arena.charPtr(st.name());
        long ptrValues = arena.charArrayPtr(values);
        long ptrLengths = arena.intArrayPtr(lengths);
        long ptrFormats = arena.intArrayPtr(formats);

        int code;

        // TODO: check code
        code = _sendExecPrepared(
                connPtr,
                ptrName,
                nParams,
                ptrValues,
                ptrLengths,
                ptrFormats,
                resultFormat
        );

        // TODO: check code
        code = _setChunkedMode(connPtr, 5);

        Acc acc = folder.init();
        Fin fin = null;

        long resPtr;
        do {
            resPtr = _getResult(connPtr);
            try (Result res = Result.make(resPtr, connPtr)) {
                switch (res.status()) {
                    case PGRES.TUPLES_CHUNK, PGRES.SINGLE_TUPLE -> {
                        acc = res.prefold(folder);
                    }
                    case PGRES.TUPLES_OK -> {
                        fin = folder.finalize(acc);
                    }
                    default -> {
                        throw Err.error("foo");
                    }
                }

            }
            // PGRES_TUPLES_CHUNK // PGRES_SINGLE_TUPLE
            // PGRES_TUPLES_OK

        } while (resPtr != NULL);

        return fin;
    }



    private static native void _clear(long connPtr);

    @Override
    public void close() {
        if (!isClosed) {
            isClosed = true;
            _clear(connPtr);
        }
    }
}
