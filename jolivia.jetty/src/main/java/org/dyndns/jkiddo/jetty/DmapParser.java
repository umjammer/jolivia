package org.dyndns.jkiddo.jetty;

import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

import org.eclipse.jetty.http.HttpCompliance;
import org.eclipse.jetty.http.HttpException;
import org.eclipse.jetty.http.HttpParser;


/**
 * A {@link HttpParser} that accepts HTTP/1.1 requests without a {@code Host} header, as sent by some DMAP clients.
 * <p>
 * Jetty rejects such requests with "400 No Host" and offers no compliance mode to relax that, so the parser's
 * private host field is pre-filled with a placeholder when the header block about to be parsed lacks a host header.
 */
public class DmapParser extends HttpParser {

    private static final Logger logger = System.getLogger(DmapParser.class.getName());

    /** Placeholder, compared by identity */
    @SuppressWarnings("StringOperationCanBeSimplified")
    private static final String NO_HOST = new String("");

    private static final VarHandle PARSED_HOST;

    static {
        VarHandle parsedHost = null;
        try {
            parsedHost = MethodHandles.privateLookupIn(HttpParser.class, MethodHandles.lookup()).findVarHandle(HttpParser.class, "_parsedHost", String.class);
        } catch (ReflectiveOperationException | RuntimeException e) {
            logger.log(Level.WARNING, "Cannot relax the Host header requirement, requests without Host header will be rejected", e);
        }
        PARSED_HOST = parsedHost;
    }

    public DmapParser(RequestHandler handler, int maxHeaderBytes, HttpCompliance compliance) {
        super(handler, maxHeaderBytes, compliance);
    }

    @Override
    protected boolean parseFields(ByteBuffer buffer) {
        if (PARSED_HOST != null && getState() == State.HEADER && PARSED_HOST.get(this) == null && headerBlockLacksHost(buffer))
            PARSED_HOST.set(this, NO_HOST);
        return super.parseFields(buffer);
    }

    @Override
    protected void checkViolation(HttpCompliance.Violation violation) throws HttpException.RuntimeException {
        // a host header split across buffers was not seen when the placeholder was set
        if (violation == HttpCompliance.Violation.DUPLICATE_HOST_HEADERS && PARSED_HOST != null && PARSED_HOST.get(this) == NO_HOST)
            return;
        super.checkViolation(violation);
    }

    /**
     * @return true if the end of the header block is within the buffer and no {@code Host} field precedes it
     */
    private static boolean headerBlockLacksHost(ByteBuffer buffer) {
        String remaining = StandardCharsets.ISO_8859_1.decode(buffer.slice()).toString().toLowerCase(Locale.ROOT);
        int end = remaining.indexOf("\r\n\r\n");
        if (end < 0)
            end = remaining.indexOf("\n\n");
        if (end < 0)
            return false;
        String headers = "\n" + remaining.substring(0, end);
        return !headers.contains("\nhost:");
    }
}
