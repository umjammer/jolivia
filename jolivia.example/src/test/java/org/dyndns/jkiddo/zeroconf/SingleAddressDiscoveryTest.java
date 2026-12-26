package org.dyndns.jkiddo.zeroconf;

import java.net.InetAddress;
import java.util.List;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;


class SingleAddressDiscoveryTest {

    static InetAddress ip(String literal) throws Exception {
        return InetAddress.getByName(literal);
    }

    @Test
    void select() throws Exception {
        InetAddress ethernet = ip("192.168.0.3"), wifi = ip("192.168.0.7"), vpn = ip("10.0.0.1"), v6 = ip("2001:db8::1");
        List<InetAddress> all = List.of(v6, wifi, ethernet);
        assertEquals(wifi, SingleAddressDiscovery.select(all, wifi, ethernet));
        assertEquals(wifi, SingleAddressDiscovery.select(all, vpn, wifi));
        assertEquals(ethernet, SingleAddressDiscovery.select(all, null, null));
        assertEquals(wifi, SingleAddressDiscovery.select(List.of(v6, wifi), ethernet, ethernet));
        assertEquals(v6, SingleAddressDiscovery.select(List.of(v6), null, null));
        assertNull(SingleAddressDiscovery.select(List.of(), ethernet, ethernet));
    }

    @Test
    void atMostOne() {
        assertTrue(new SingleAddressDiscovery().getInetAddresses().length <= 1);
    }
}
