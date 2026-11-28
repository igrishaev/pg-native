package pg.jni.codec;

import pg.jni.OID;

import java.util.HashMap;
import java.util.Map;

public class Codecs {

    private static final Map<Integer, ICodec> codecs;

    public static ICodec get(int i) {
        return codecs.get(i);
    }

    static {
        codecs = new HashMap<>();
        codecs.put(OID.BOOL, new BOOL());
        codecs.put(OID.INT4, new INT4());
        codecs.put(OID.TEXT, new TEXT());
    }
}
