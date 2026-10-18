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

package org.dyndns.jkiddo.service.daap.client;

import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.net.InetAddress;
import javax.jmdns.JmDNS;
import javax.jmdns.NetworkTopologyEvent;
import javax.jmdns.ServiceEvent;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.dyndns.jkiddo.IDiscoverer;
import org.dyndns.jkiddo.service.dacp.client.IPairingDatabase;
import org.dyndns.jkiddo.service.dacp.client.ITouchRemoteResource;
import org.dyndns.jkiddo.service.dacp.server.ITouchAbleServerResource;
import org.dyndns.jkiddo.zeroconf.IZeroconfManager;


@Singleton
public class PairedRemoteDiscoverer implements IDiscoverer {

    private static final Logger logger = System.getLogger(PairedRemoteDiscoverer.class.getName());

    private final IZeroconfManager mDNS;
    private final IPairingDatabase database;
    private final IClientSessionListener clientSessionListener;

    @Inject
    public PairedRemoteDiscoverer(IZeroconfManager mDNS, IPairingDatabase database, IClientSessionListener clientSessionListener) {
        this.mDNS = mDNS;
        this.database = database;
        this.clientSessionListener = clientSessionListener;
        this.mDNS.addServiceListener(ITouchAbleServerResource.TOUCH_ABLE_SERVER, this);
        this.mDNS.addServiceListener(ITouchAbleServerResource.DACP_TYPE, this);
        this.mDNS.addServiceListener(ITouchRemoteResource.TOUCH_REMOTE_CLIENT, this);
        this.mDNS.addNetworkTopologyListener(this);
    }

    @Override
    public void serviceAdded(ServiceEvent event) {
        logger.log(Level.INFO, "ADD: {0}", event.getDNS().getServiceInfo(event.getType(), event.getName()));
        //serviceResolved(event);
    }

    @Override
    public void serviceRemoved(ServiceEvent event) {
        logger.log(Level.INFO, "REMOVE: {0}", event.getDNS().getServiceInfo(event.getType(), event.getName()));
        String code = database.findCode(event.getInfo().getName());
        if (code != null) {
            logger.log(Level.DEBUG, "Unpairing ... ");
            this.clientSessionListener.tearDownSession(event.getInfo().getServer(), event.getInfo().getPort());
        }
    }

    @Override
    public void serviceResolved(ServiceEvent event) {
        logger.log(Level.INFO, "ADD: {0}", event.getDNS().getServiceInfo(event.getType(), event.getName()));

        String code = database.findCode(event.getInfo().getName());
        if (code != null) {
            try {
                logger.log(Level.DEBUG, "About to pair with {0}", event.getInfo().getServer());
                // If code is != null, we previously have been paired with this library. It does not mean that we still are.
                String host;
                //if (!Strings.isNullOrEmpty(event.getInfo().getServer()))
                //    host = event.getInfo().getServer();
                //else
                host = event.getInfo().getHostAddresses()[0];

                this.clientSessionListener.registerNewSession(new Session(host, event.getInfo().getPort(), code));
            } catch (Exception e) {
                logger.log(Level.WARNING, "Could not establish session with client - erasing previously submitted code", e);
                database.updateCode(event.getInfo().getName(), null);
            }
        } else {
            logger.log(Level.DEBUG, "No matching code could be found to service: {0}", event.getInfo().getName());
        }
    }

    @Override
    public void inetAddressAdded(NetworkTopologyEvent event) {
        JmDNS mdns = event.getDNS();
        InetAddress address = event.getInetAddress();
        logger.log(Level.INFO, "Registered PairedRemoteDiscoverer @ {0}", address.getHostAddress());
        mdns.addServiceListener(ITouchAbleServerResource.TOUCH_ABLE_SERVER, this);
        mdns.addServiceListener(ITouchAbleServerResource.DACP_TYPE, this);
        mdns.addServiceListener(ITouchRemoteResource.TOUCH_REMOTE_CLIENT, this);
    }

    @Override
    public void inetAddressRemoved(NetworkTopologyEvent event) {
        JmDNS mdns = event.getDNS();
        mdns.removeServiceListener(ITouchAbleServerResource.TOUCH_ABLE_SERVER, this);
        mdns.removeServiceListener(ITouchAbleServerResource.DACP_TYPE, this);
        mdns.removeServiceListener(ITouchRemoteResource.TOUCH_REMOTE_CLIENT, this);
        mdns.unregisterAllServices();
    }
}
