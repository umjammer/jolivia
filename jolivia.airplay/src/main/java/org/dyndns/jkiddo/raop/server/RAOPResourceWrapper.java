package org.dyndns.jkiddo.raop.server;

import java.io.IOException;
import java.net.Inet4Address;
import java.net.InetSocketAddress;
import java.util.Map;

import com.google.common.collect.Maps;
import io.netty.bootstrap.ServerBootstrap;
import io.netty.channel.ChannelHandler.Sharable;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.netty.channel.ChannelOption;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.MultiThreadIoEventLoopGroup;
import io.netty.channel.group.ChannelGroup;
import io.netty.channel.group.DefaultChannelGroup;
import io.netty.channel.nio.NioIoHandler;
import io.netty.channel.socket.nio.NioServerSocketChannel;
import io.netty.util.concurrent.DefaultEventExecutorGroup;
import io.netty.util.concurrent.EventExecutorGroup;
import io.netty.util.concurrent.GlobalEventExecutor;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import org.dyndns.jkiddo.raop.ISpeakerListener;
import org.dyndns.jkiddo.raop.server.airreceiver.RaopRtspPipelineFactory;
import org.dyndns.jkiddo.service.dmap.MDNSResource;
import org.dyndns.jkiddo.service.dmap.Util;
import org.dyndns.jkiddo.zeroconf.IZeroconfManager;


public class RAOPResourceWrapper extends MDNSResource {

    public static final String RAOP_PORT_NAME = "RAOP_PORT_NAME";

    private final EventLoopGroup eventLoopGroup = new MultiThreadIoEventLoopGroup(NioIoHandler.newFactory());
    private final ChannelGroup allChannels = new DefaultChannelGroup(GlobalEventExecutor.INSTANCE);
    private final EventExecutorGroup channelExecutorGroup = new DefaultEventExecutorGroup(4);

    private final byte[] hardwareAddressBytes = Util.getHardwareAddress();
    private final String hardwareAddressString = Util.toHexString(Util.getHardwareAddress());

    private final String name;

    private final IPlayingInformation playingInformation;

    private final ServerBootstrap airTunesRtspBootstrap;

    @Inject
    public RAOPResourceWrapper(IZeroconfManager mDNS, @Named(RAOP_PORT_NAME) Integer port, @Named(Util.APPLICATION_NAME) String applicationName, IPlayingInformation iPlayingInformation) throws IOException {
        super(mDNS, port);
        this.playingInformation = iPlayingInformation;
        this.name = applicationName;
        this.register();

        ChannelInboundHandlerAdapter channel = new CloseOnShutdownHandler();

        airTunesRtspBootstrap = new ServerBootstrap().group(eventLoopGroup).channel(NioServerSocketChannel.class);
        airTunesRtspBootstrap.childHandler(new RaopRtspPipelineFactory(hardwareAddressBytes, channelExecutorGroup, eventLoopGroup, channel, playingInformation));
        airTunesRtspBootstrap.option(ChannelOption.SO_REUSEADDR, true);
        airTunesRtspBootstrap.childOption(ChannelOption.TCP_NODELAY, true);
        airTunesRtspBootstrap.childOption(ChannelOption.SO_KEEPALIVE, true);
        allChannels.add(airTunesRtspBootstrap.bind(new InetSocketAddress(Inet4Address.getByName("0.0.0.0"), this.port)).syncUninterruptibly().channel());
    }

    @Sharable
    private class CloseOnShutdownHandler extends ChannelInboundHandlerAdapter {

        @Override
        public void channelActive(ChannelHandlerContext ctx) throws Exception {
            allChannels.add(ctx.channel());
            super.channelActive(ctx);
        }
    }

    // http://nto.github.io/AirPlay.html
    // http://cocoadev.com/wiki/AirTunesRendezvous
    @Override
    protected IZeroconfManager.ServiceInfo getServiceInfoToRegister() {
        Map<String, String> map = Maps.newHashMap();

        map.put("am", "Jolivia,1");
        // map.put("am", "AirPort4,107");
        map.put("ch", "2");
        map.put("cn", "0,1");
        map.put("da", "true");
        map.put("ek", "1");
        map.put("et", "0,1");
        map.put("md", "0,1,2");
        // map.put("fv", "76300.7");
        map.put("pw", "false");
        map.put("sm", "false");
        // map.put("sf", "0x1");
        map.put("sr", "44100");
        map.put("ss", "16");
        // map.put("sv", "false");
        map.put("tp", "UDP");
        // map.put("tp", "TCP,UDP");
        map.put("txtvers", "1");
        map.put("vn", "65537");
        map.put("vs", "105.1");

        // ...

        // map.put("txtvers", "1");
        // map.put("tp", "UDP");
        // map.put("ch", "2");
        // map.put("ss", "16");
        // map.put("sr", "44100");
        // map.put("pw", "false");
        // map.put("sm", "false");
        // map.put("sv", "false");
        // map.put("ek", "1");
        // map.put("et", "0,1");
        // map.put("cn", "0,1");
        // map.put("vn", "3");

        return new IZeroconfManager.ServiceInfo(ISpeakerListener.RAOP_TYPE, hardwareAddressString + "@" + name, this.port, map);
    }

    @Override
    public void deRegister() {
        super.deRegister();
        allChannels.close().awaitUninterruptibly();
        eventLoopGroup.shutdownGracefully();
        channelExecutorGroup.shutdownGracefully();
    }
}
