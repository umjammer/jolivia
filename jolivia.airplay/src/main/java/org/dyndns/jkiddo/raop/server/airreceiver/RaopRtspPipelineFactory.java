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

import io.netty.channel.ChannelHandler;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.ChannelPipeline;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.socket.SocketChannel;
import io.netty.handler.codec.http.HttpObjectAggregator;
import io.netty.handler.codec.rtsp.RtspDecoder;
import io.netty.handler.codec.rtsp.RtspEncoder;
import io.netty.util.concurrent.EventExecutorGroup;
import org.dyndns.jkiddo.raop.server.IPlayingInformation;


/**
 * Factory for AirTunes/RAOP RTSP channels
 */
public class RaopRtspPipelineFactory extends ChannelInitializer<SocketChannel> {

    private final byte[] hardwareAddressBytes;
    private final EventExecutorGroup channelExecutorGroup;
    private final EventLoopGroup rtpEventLoopGroup;
    private final ChannelHandler channel;
    private final IPlayingInformation playingInformation;

    public RaopRtspPipelineFactory(byte[] hardwareAddressBytes, EventExecutorGroup channelExecutorGroup, EventLoopGroup rtpEventLoopGroup, ChannelHandler channel, IPlayingInformation playingInformation) {
        this.hardwareAddressBytes = hardwareAddressBytes;
        this.channelExecutorGroup = channelExecutorGroup;
        this.rtpEventLoopGroup = rtpEventLoopGroup;
        this.channel = channel;
        this.playingInformation = playingInformation;
    }

    @Override
    protected void initChannel(SocketChannel ch) throws Exception {
        final int maxRequestSize = 65536;
        ChannelPipeline pipeline = ch.pipeline();

        pipeline.addLast("closeOnShutdownHandler", channel);
        pipeline.addLast("decoder", new RtspDecoder(4096, 8192, maxRequestSize * 2));
        pipeline.addLast("aggregator", new HttpObjectAggregator(maxRequestSize));
        pipeline.addLast("encoder", new RtspEncoder());
        pipeline.addLast(channelExecutorGroup, "logger", new RtspLoggingHandler());
        pipeline.addLast(channelExecutorGroup, "challengeResponse", new RaopRtspChallengeResponseHandler(this.hardwareAddressBytes));
        pipeline.addLast(channelExecutorGroup, "header", new RaopRtspHeaderHandler());
        pipeline.addLast(channelExecutorGroup, "options", new RaopRtspOptionsHandler());
        pipeline.addLast(channelExecutorGroup, "audio", new RaopAudioHandler(rtpEventLoopGroup, channelExecutorGroup, playingInformation));
        pipeline.addLast(channelExecutorGroup, "unsupportedResponse", new RtspUnsupportedResponseHandler());
        /* Exceptions travel towards the tail of the pipeline */
        pipeline.addLast(channelExecutorGroup, "exceptionLogger", new ExceptionLoggingHandler());
        pipeline.addLast(channelExecutorGroup, "errorResponse", new RtspErrorResponseHandler());
    }

}
