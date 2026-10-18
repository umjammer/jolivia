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

import java.util.logging.Level;
import java.util.logging.Logger;

import io.netty.channel.ChannelDuplexHandler;
import io.netty.channel.ChannelHandler.Sharable;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelPromise;


/**
 * Logs incoming and outgoing RTP packets
 */
@Sharable
public class RtpLoggingHandler extends ChannelDuplexHandler {

    private static final Logger LOGGER = Logger.getLogger(RtpLoggingHandler.class.getName());

    @Override
    public void channelRead(ChannelHandlerContext ctx, Object msg) throws Exception {
        if (msg instanceof RtpPacket packet) {
            Level level = getPacketLevel(packet);
            if (LOGGER.isLoggable(level))
                LOGGER.log(level, ctx.channel().remoteAddress() + "> " + packet);
        }

        super.channelRead(ctx, msg);
    }

    @Override
    public void write(ChannelHandlerContext ctx, Object msg, ChannelPromise promise) throws Exception {
        if (msg instanceof RtpPacket packet) {
            Level level = getPacketLevel(packet);
            if (LOGGER.isLoggable(level))
                LOGGER.log(level, ctx.channel().remoteAddress() + "< " + packet);
        }

        super.write(ctx, msg, promise);
    }

    private Level getPacketLevel(RtpPacket packet) {
        return switch (packet) {
            case RaopRtpPacket.Audio audio -> Level.FINEST;
            case RaopRtpPacket.RetransmitRequest retransmitRequest -> Level.FINEST;
            case RaopRtpPacket.Timing timing -> Level.FINEST;
            case null, default -> Level.FINE;
        };
    }
}
