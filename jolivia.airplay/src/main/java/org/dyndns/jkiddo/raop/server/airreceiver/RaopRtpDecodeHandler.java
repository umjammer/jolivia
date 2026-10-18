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

import java.util.List;
import java.util.logging.Logger;

import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelHandler.Sharable;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.socket.DatagramPacket;
import io.netty.handler.codec.MessageToMessageDecoder;


/**
 * Decodes incoming packets, emitting instances of {@link RaopRtpPacket}
 */
@Sharable
public class RaopRtpDecodeHandler extends MessageToMessageDecoder<DatagramPacket> {

    private static final Logger LOGGER = Logger.getLogger(RaopRtpDecodeHandler.class.getName());

    @Override
    protected void decode(ChannelHandlerContext ctx, DatagramPacket msg, List<Object> out) throws Exception {
        /*
         * The packets rely on the buffer's capacity being the packet's length, and the received buffer is released after decoding, so copy it
         */
        try {
            out.add(RaopRtpPacket.decode(Unpooled.copiedBuffer(msg.content())));
        } catch (InvalidPacketException e1) {
            LOGGER.warning(e1.getMessage());
        }
    }
}
