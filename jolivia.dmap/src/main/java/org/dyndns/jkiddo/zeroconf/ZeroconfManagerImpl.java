package org.dyndns.jkiddo.zeroconf;

import java.io.IOException;
import javax.jmdns.JmmDNS;
import javax.jmdns.NetworkTopologyDiscovery;
import javax.jmdns.NetworkTopologyListener;
import javax.jmdns.ServiceListener;


public class ZeroconfManagerImpl implements IZeroconfManager {

    private final JmmDNS mdns;

    public ZeroconfManagerImpl() {
        // must be set before the first use of JmmDNS
        NetworkTopologyDiscovery.Factory.setClassDelegate(SingleAddressDiscovery::new);
        mdns = JmmDNS.Factory.getInstance();
    }

    @Override
    public void registerService(ServiceInfo serviceInfo) throws IOException {
        // JmmDNS registers it also with addresses which appear later
        mdns.registerService(IZeroconfManager.ServiceInfo.toServiceInfo(serviceInfo));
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
