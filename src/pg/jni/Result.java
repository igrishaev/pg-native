package pg.jni;

import pg.jni.codec.Codecs;
import pg.jni.codec.ICodec;
import pg.jni.fold.IFolder;

import java.nio.ByteBuffer;
import java.util.Iterator;

public class Result implements AutoCloseable, Iterable<Row> {

    private final static long NULL;
    static {
        Native.loadLib();
        NULL = Native.getNull();
    }

    private final long resPtr;
    private final long connPtr;
    private boolean isClosed;

    private Result(long resPtr, long connPtr, boolean isClosed) {
        this.resPtr = resPtr;
        this.connPtr = connPtr;
        this.isClosed = isClosed;
    }

    public static Result make(long resPtr, long connPtr) {
        if (resPtr == NULL) {
            throw Err.error("result has failed (got NULL)");
        }
        return new Result(resPtr, connPtr, false);
    }

    private static native int _status(long result);
    public int status() {
        return _status(resPtr);
    }

    private static native int _nParams(long result);
    public int nParams() {
        return _nParams(resPtr);
    }

    private static native int _paramType(long result, int n);
    public int paramType(int n) {
        return _paramType(resPtr, n);
    }

    private static native String _colName(long result, int col);
    public String colName(int col) {
        return _colName(resPtr, col);
    }

    private static native int _colType(long result, int col);
    public int colType(int col) {
        return _colType(resPtr, col);
    }

    private static native int _colFormat(long result, int col);
    public int colFormat(int col) {
        return _colFormat(resPtr, col);
    }

    private static native int _colCount(long result);
    public int colCount() {
        return _colCount(resPtr);
    }

    private static native int _rowCount(long result);
    public int rowCount() {
        return _rowCount(resPtr);
    }

    private static native int _isNull(long result, int row, int col);
    public int isNull(int row, int col) {
        return _isNull(resPtr, row, col);
    }

    public Result checkStatus(int statusOK) {
        int status = status();
        if (status != statusOK) {
            String message = Connection._errorMessage(connPtr);
            throw Err.error("wrong result status, expected: %s, got: %s, error: %s", statusOK, status, message);
        }
        return this;
    }

    public <Acc,Fin> Acc prefold(IFolder<Acc,Fin> folder) {
        Acc acc = folder.init();
        for (Row row: this) {
            acc = folder.append(acc, row);
        }
        return acc;
    }

    public <Acc,Fin> Fin fold(IFolder<Acc,Fin> folder) {
        Acc acc = prefold(folder);
        return folder.finalize(acc);
    }



    private static native String _getValueStr(long result, int row, int col);
    private static native byte[] _getValueBuf(long result, int row, int col);

    public Object getValue(int row, int col, int type, int format) {
        final int isNull = isNull(row, col);
        if (isNull == 1) {
            return null;
        }
        final ICodec codec = Codecs.get(type);
        if (codec == null) {
            throw Err.error("unsupported postgres type: %s", type);
        }
        if (format == 0) {
            String str = _getValueStr(resPtr, row, col);
            return codec.decodeTxt(str);
        } else {
            byte[] buf = _getValueBuf(resPtr, row, col);
            ByteBuffer bb = ByteBuffer.wrap(buf);
            return codec.decodeBin(bb);
        }
    }

    private static native void _clear(long result);
    @Override
    public void close() {
        if (!isClosed) {
            isClosed = true;
            _clear(resPtr);
        }
    }

    @Override
    public Iterator<Row> iterator() {
        return new Iterator<>() {
            private final int nRows = rowCount();
            private int i = 0;
            private final Row row = Row.make(Result.this);
            @Override
            public boolean hasNext() {
                return i < nRows;
            }
            @Override
            public Row next() {
                row.setRow(i);
                i++;
                return row;
            }
        };
    }
}
