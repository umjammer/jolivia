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

import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.netty.handler.codec.http.DefaultFullHttpResponse;
import io.netty.handler.codec.http.HttpRequest;
import io.netty.handler.codec.http.HttpResponse;
import io.netty.handler.codec.rtsp.RtspMethods;
import io.netty.handler.codec.rtsp.RtspResponseStatuses;
import io.netty.handler.codec.rtsp.RtspVersions;
import io.netty.util.ReferenceCountUtil;


/**
 * Handles RTSP OPTIONS requests.
 * <p>
 * iTunes sends those to verify that we're a legitimate device, by including a Apple-Request header and expecting an appropriate Apple-Response
 */
public class RaopRtspOptionsHandler extends ChannelInboundHandlerAdapter {

    private static final String HeaderPublic = "Public";

    private static final String Options = RaopRtspMethods.ANNOUNCE.name() + ", " + RaopRtspMethods.SETUP.name() + ", " + RaopRtspMethods.RECORD.name() + ", " + RaopRtspMethods.PAUSE.name() + ", " + RaopRtspMethods.FLUSH.name() + ", " + RtspMethods.TEARDOWN.name() + ", " + RaopRtspMethods.OPTIONS.name() + ", " + RaopRtspMethods.GET_PARAMETER.name() + ", " + RaopRtspMethods.SET_PARAMETER.name();

    @Override
    public void channelRead(ChannelHandlerContext ctx, Object msg) throws Exception {
        if (msg instanceof HttpRequest req && RtspMethods.OPTIONS.equals(req.method())) {
            try {
                HttpResponse response = new DefaultFullHttpResponse(RtspVersions.RTSP_1_0, RtspResponseStatuses.OK);
                response.headers().set(HeaderPublic, Options);
                ctx.channel().writeAndFlush(response);
            } finally {
                ReferenceCountUtil.release(msg);
            }
        } else {
            super.channelRead(ctx, msg);
        }
    }
}
