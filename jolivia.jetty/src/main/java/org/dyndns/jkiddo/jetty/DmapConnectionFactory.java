package org.dyndns.jkiddo.jetty;

import org.eclipse.jetty.http.HttpCompliance;
import org.eclipse.jetty.http.HttpParser;
import org.eclipse.jetty.io.Connection;
import org.eclipse.jetty.io.EndPoint;
import org.eclipse.jetty.server.Connector;
import org.eclipse.jetty.server.HttpConfiguration;
import org.eclipse.jetty.server.HttpConnectionFactory;
import org.eclipse.jetty.server.internal.HttpConnection;


public class DmapConnectionFactory extends HttpConnectionFactory {

    @Override
    public Connection newConnection(Connector connector, EndPoint endPoint) {
        HttpConnection conn = new DmapConnection(getHttpConfiguration(), connector, endPoint);
        conn.setTransferEncodingChunkMaxLength(getTransferEncodingChunkMaxLength());
        return configure(conn, connector, endPoint);
    }
}

class DmapConnection extends HttpConnection {

    public DmapConnection(HttpConfiguration config, Connector connector, EndPoint endPoint) {
        super(config, connector, endPoint);
    }

    @Override
    protected HttpParser newHttpParser(HttpCompliance compliance) {
        HttpParser parser = super.newHttpParser(compliance);
        DmapParser dmapParser = new DmapParser((HttpParser.RequestHandler) parser.getHandler(), getHttpConfiguration().getRequestHeaderSize(), compliance);
        dmapParser.setHeaderCacheSize(parser.getHeaderCacheSize());
        dmapParser.setHeaderCacheCaseSensitive(parser.isHeaderCacheCaseSensitive());
        return dmapParser;
    }
}
