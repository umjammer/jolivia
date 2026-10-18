package org.dyndns.jkiddo.zeroconf;

import java.io.IOException;
import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import javax.jmdns.JmmDNS;
import javax.jmdns.NetworkTopologyEvent;
import javax.jmdns.NetworkTopologyListener;
import javax.jmdns.ServiceListener;


public class ZeroconfManagerImpl implements IZeroconfManager, NetworkTopologyListener {

    private static final Logger logger = System.getLogger(ZeroconfManagerImpl.class.getName());

    private final JmmDNS mdns;
    private javax.jmdns.ServiceInfo info;

    public ZeroconfManagerImpl() {
        mdns = JmmDNS.Factory.getInstance();
    }

    @Override
    public void registerService(ServiceInfo serviceInfo) throws IOException {
        info = IZeroconfManager.ServiceInfo.toServiceInfo(serviceInfo);
        mdns.registerService(info);
        mdns.addNetworkTopologyListener(this);
    }

    @Override
    public void unregisterService(ServiceInfo serviceInfo) {
        mdns.unregisterService(IZeroconfManager.ServiceInfo.toServiceInfo(serviceInfo));
    }

    @Override
    public void unregisterAllServices() {
        mdns.unregisterAllServices();
    }

    @Override
    public synchronized void inetAddressAdded(NetworkTopologyEvent event) {
        try {
            event.getDNS().registerService(info);
        } catch (IOException e) {
            logger.log(Level.ERROR, e.getMessage(), e);
        }
    }

    @Override
    public synchronized void inetAddressRemoved(NetworkTopologyEvent event) {
        event.getDNS().unregisterService(info);
    }

    @Override
    public void addServiceListener(String type, ServiceListener listener) {
        this.mdns.addServiceListener(type, listener);
    }

    @Override
    public void addNetworkTopologyListener(NetworkTopologyListener listener) {
        this.mdns.addNetworkTopologyListener(listener);
    }

    @Override
    public void close() throws IOException {
        this.mdns.close();
    }
}
