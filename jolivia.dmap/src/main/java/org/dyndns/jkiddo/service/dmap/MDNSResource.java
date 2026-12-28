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

package org.dyndns.jkiddo.service.dmap;

import java.io.IOException;
import java.lang.System.Logger;
import java.net.InetAddress;

import org.dyndns.jkiddo.zeroconf.IZeroconfManager;


public abstract class MDNSResource {

    private final IZeroconfManager mDNS;
    protected final Integer port;

    private static final Logger logger = System.getLogger(MDNSResource.class.getName());
    public final String hostname = InetAddress.getLocalHost().getHostName();

    public static final String MACHINE_ID_KEY = "Machine ID";
    public static final String DATABASE_ID_KEY = "Database ID";
    public static final String TXT_VERSION_KEY = "txtvers";
    public static final String TXT_VERSION = "1";
    public static final String ITSH_VERSION_KEY = "iTSh Version";
    public static final String VERSION_KEY = "Version";
    public static final String MACHINE_NAME_KEY = "Machine Name";

    /** the service name of the touch-able server, paired remotes know it */
    public static final String MID = "FAE42441153E483B";

    private IZeroconfManager.ServiceInfo serviceInfo;

    public MDNSResource(IZeroconfManager mDNS, Integer port) throws IOException {
        this.mDNS = mDNS;
        this.port = port;
    }

    /** @return 12 hex digits, unique for the server name */
    protected static String machineId(String name) {
        return "%012X".formatted(Util.toServerId("machine", name) & 0xffff_ffff_ffffL);
    }

    /** @return 16 hex digits, unique for the server name */
    protected static String databaseId(String name) {
        return "%016X".formatted(Util.toServerId("database", name));
    }

    /** @return "0x" and 16 hex digits, unique for the server name */
    protected static String mid(String name) {
        return "0x%016X".formatted(Util.toServerId("mid", name));
    }

    // http://www.dns-sd.org/ServiceTypes.html
    abstract protected IZeroconfManager.ServiceInfo getServiceInfoToRegister();

    public void deRegister() {
        this.mDNS.unregisterService(serviceInfo);
    }

    public synchronized void register() throws IOException {
        serviceInfo = getServiceInfoToRegister();
        mDNS.registerService(serviceInfo);
    }
}
