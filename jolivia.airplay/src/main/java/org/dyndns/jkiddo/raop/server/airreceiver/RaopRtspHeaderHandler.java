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

import io.netty.channel.ChannelDuplexHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelPromise;
import io.netty.handler.codec.http.HttpRequest;
import io.netty.handler.codec.http.HttpResponse;


/**
 * Adds a few default headers to every RTSP response
 */
public class RaopRtspHeaderHandler extends ChannelDuplexHandler {

    private static final String HeaderCSeq = "CSeq";

    private static final String HeaderAudioJackStatus = "Audio-Jack-Status";
    private static final String HeaderAudioJackStatusDefault = "connected; type=analog";

    /*
     * private static final String HeaderAudioLatency = "Audio-Latency"; private static final long HeaderAudioLatencyFrames = 88400;
     */

    private String m_cseq;

    @Override
    public void channelRead(ChannelHandlerContext ctx, Object msg) throws Exception {
        if (msg instanceof HttpRequest req) {
            synchronized (this) {
                if (req.headers().contains(HeaderCSeq)) {
                    m_cseq = req.headers().get(HeaderCSeq);
                } else {
                    throw new ProtocolException("No CSeq header");
                }
            }
        }

        super.channelRead(ctx, msg);
    }

    @Override
    public void write(ChannelHandlerContext ctx, Object msg, ChannelPromise promise) throws Exception {
        if (msg instanceof HttpResponse resp) {
            synchronized (this) {
                if (m_cseq != null)
                    resp.headers().set(HeaderCSeq, m_cseq);

                resp.headers().set(HeaderAudioJackStatus, HeaderAudioJackStatusDefault);
                // resp.setHeader(HeaderAudioLatency, Long.toString(HeaderAudioLatencyFrames));
            }
        }

        super.write(ctx, msg, promise);
    }
}
