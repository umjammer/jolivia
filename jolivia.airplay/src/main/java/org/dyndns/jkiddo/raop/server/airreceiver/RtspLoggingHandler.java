/*
 * This file is part of AirReceiver.
 *
 * AirReceiver is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * AirReceiver is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with AirReceiver.  If not, see <http://www.gnu.org/licenses/>.
 */

package org.dyndns.jkiddo.raop.server.airreceiver;

import java.nio.charset.Charset;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

import io.netty.channel.ChannelDuplexHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelPromise;
import io.netty.handler.codec.http.FullHttpRequest;
import io.netty.handler.codec.http.HttpRequest;
import io.netty.handler.codec.http.HttpResponse;


/**
 * Logs RTSP requests and responses.
 */
public class RtspLoggingHandler extends ChannelDuplexHandler {

    private static final Logger logger = Logger.getLogger(RtspLoggingHandler.class.getName());

    @Override
    public void channelActive(ChannelHandlerContext ctx) throws Exception {
        logger.log(Level.INFO, "Client " + ctx.channel().remoteAddress() + " connected on " + ctx.channel().localAddress());
        super.channelActive(ctx);
    }

    @Override
    public void channelRead(ChannelHandlerContext ctx, Object msg) throws Exception {
        try {
            Level level = Level.FINE;
            if (msg instanceof HttpRequest req && logger.isLoggable(level)) {
                String content = req instanceof FullHttpRequest full ? full.content().toString(Charset.defaultCharset()) : "";

                StringBuilder s = new StringBuilder();
                s.append(">");
                s.append(req.method());
                s.append(" ");
                s.append(req.uri());
                s.append("\n");
                for (Map.Entry<String, String> header : req.headers()) {
                    s.append("  ");
                    s.append(header.getKey());
                    s.append(": ");
                    s.append(header.getValue());
                    s.append("\n");
                }
                s.append(content);
                logger.log(Level.FINE, s.toString());
            }
        } catch (Exception e) {
            logger.log(Level.SEVERE, e.getMessage(), e);
        }

        super.channelRead(ctx, msg);
    }

    @Override
    public void write(ChannelHandlerContext ctx, Object msg, ChannelPromise promise) throws Exception {
        Level level = Level.FINE;
        if (msg instanceof HttpResponse resp && logger.isLoggable(level)) {
            StringBuilder s = new StringBuilder();
            s.append("<");
            s.append(resp.status().code());
            s.append(" ");
            s.append(resp.status().reasonPhrase());
            s.append("\n");
            for (Map.Entry<String, String> header : resp.headers()) {
                s.append("  ");
                s.append(header.getKey());
                s.append(": ");
                s.append(header.getValue());
                s.append("\n");
            }
            logger.log(Level.FINE, s.toString());
        }

        super.write(ctx, msg, promise);
    }
}
