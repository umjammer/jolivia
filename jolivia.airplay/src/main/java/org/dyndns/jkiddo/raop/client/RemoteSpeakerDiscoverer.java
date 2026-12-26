/*
 * Copyright (c) 2013 Jens Kristian Villadsen.
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the GNU Public License v3.0
 * which accompanies this distribution, and is available at
 * http://www.gnu.org/licenses/gpl.html
 *
 * Contributors:
 *     Jens Kristian Villadsen - Lead developer, owner and creator
 */

package org.dyndns.jkiddo.raop.client;

import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.net.InetAddress;
import java.util.HashMap;
import java.util.Map;
import javax.jmdns.JmDNS;
import javax.jmdns.JmmDNS;
import javax.jmdns.NetworkTopologyEvent;
import javax.jmdns.ServiceEvent;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.dyndns.jkiddo.IDiscoverer;
import org.dyndns.jkiddo.raop.ISpeakerListener;
import org.dyndns.jkiddo.raop.client.model.Device;


@Singleton
public class RemoteSpeakerDiscoverer implements IDiscoverer {

    private static final Logger logger = System.getLogger(RemoteSpeakerDiscoverer.class.getName());

    private final JmmDNS mDNS;
    private final Map<JmDNS, InetAddress> interfaces = new HashMap<>();
    private final ISpeakerListener speakerListener;

    @Inject
    public RemoteSpeakerDiscoverer(JmmDNS mDNS, ISpeakerListener speakerListener) {
        this.mDNS = mDNS;
        this.speakerListener = speakerListener;
        this.mDNS.addServiceListener(ISpeakerListener.RAOP_TYPE, this);
        this.mDNS.addNetworkTopologyListener(this);
    }

    @Override
    public void serviceAdded(ServiceEvent event) {
        logger.log(Level.INFO, "ADD: {0}", event.getDNS().getServiceInfo(event.getType(), event.getName()));
    }

    @Override
    public void serviceRemoved(ServiceEvent event) {
        logger.log(Level.DEBUG, "REMOVE: {0}", event.getName());
        this.speakerListener.removeAvailableSpeaker(event.getInfo().getServer(), event.getInfo().getPort());
    }

    @SuppressWarnings("deprecation")
    @Override
    public void serviceResolved(ServiceEvent event) {
        // don't call JmDNS#getServiceInfo here, it fires serviceResolved again, endlessly
        logger.log(Level.INFO, "ADD: {0}", event.getInfo());
        speakerListener.registerAvailableSpeaker(DeviceConnectionService.getConnection(new Device(event.getName(), event.getInfo().getInetAddress(), event.getInfo().getPort())));
    }

    @Override
    public void inetAddressAdded(NetworkTopologyEvent event) {
        JmDNS mdns = event.getDNS();
        InetAddress address = event.getInetAddress();
        logger.log(Level.INFO, "Registered RemoteSpeakerDiscoverer @ {0}", address.getHostAddress());
        mdns.addServiceListener(ISpeakerListener.RAOP_TYPE, this);
        interfaces.put(mdns, address);
    }

    @Override
    public void inetAddressRemoved(NetworkTopologyEvent event) {
        JmDNS mdns = event.getDNS();
        mdns.removeServiceListener(ISpeakerListener.RAOP_TYPE, this);
        mdns.unregisterAllServices();
        interfaces.remove(mdns);
    }
}
