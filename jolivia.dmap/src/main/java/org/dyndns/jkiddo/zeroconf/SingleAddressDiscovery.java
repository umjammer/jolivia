package org.dyndns.jkiddo.zeroconf;

import java.io.IOException;
import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.net.DatagramSocket;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import javax.jmdns.impl.NetworkTopologyDiscoveryImpl;


/**
 * Lets mDNS use only one address of this computer. With several connections to the same network
 * (e.g. ethernet and wi-fi) every service would be announced twice, as "name" and "name (2)".
 * <p>
 * JmmDNS polls this, so another address is used when the connection goes down.
 */
class SingleAddressDiscovery extends NetworkTopologyDiscoveryImpl {

    private static final Logger logger = System.getLogger(SingleAddressDiscovery.class.getName());

    private InetAddress current;

    @Override
    public synchronized InetAddress[] getInetAddresses() {
        InetAddress selected = select(Arrays.asList(super.getInetAddresses()), defaultRouteAddress(), current);
        if (selected != null && !selected.equals(current))
            logger.log(Level.INFO, "mDNS uses " + selected.getHostAddress());
        current = selected;
        return selected == null ? new InetAddress[0] : new InetAddress[] {selected};
    }

    /**
     * @param preferred used when it is a candidate, it isn't e.g. when a vpn is the default route
     * @param current kept when the preferred one is not usable
     * @return null when there are no candidates
     */
    static InetAddress select(List<InetAddress> candidates, InetAddress preferred, InetAddress current) {
        if (preferred != null && candidates.contains(preferred)) return preferred;
        if (current != null && candidates.contains(current)) return current;
        return candidates.stream()
                .min(Comparator.comparing((InetAddress a) -> !(a instanceof Inet4Address))
                        .thenComparing(InetAddress::isLinkLocalAddress)
                        .thenComparing(InetAddress::getHostAddress))
                .orElse(null);
    }

    /** @return null when offline */
    private static InetAddress defaultRouteAddress() {
        // connecting a datagram socket only looks up the route, nothing is sent
        try (DatagramSocket socket = new DatagramSocket()) {
            socket.connect(new InetSocketAddress(InetAddress.getByAddress(new byte[] {8, 8, 8, 8}), 53));
            return socket.getLocalAddress();
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }
}
