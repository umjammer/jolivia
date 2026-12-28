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

package org.dyndns.jkiddo.guice;

import java.io.IOException;
import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.net.InetAddress;

import com.google.common.base.Strings;
import com.google.common.collect.ImmutableSet;
import com.google.common.collect.ImmutableSet.Builder;
import com.google.inject.AbstractModule;
import com.google.inject.Guice;
import com.google.inject.Injector;
import com.google.inject.name.Names;
import com.google.inject.servlet.GuiceServletContextListener;
import com.google.inject.servlet.ServletModule;
import com.google.inject.util.Modules;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import jakarta.servlet.ServletContextEvent;
import org.dyndns.jkiddo.dmp.chunks.media.AuthenticationMethod.PasswordMethod;
import org.dyndns.jkiddo.jetty.JoliviaExceptionMapper;
import org.dyndns.jkiddo.jetty.ProxyFilter;
import org.dyndns.jkiddo.logic.interfaces.IImageStoreReader;
import org.dyndns.jkiddo.logic.interfaces.IMusicStoreReader;
import org.dyndns.jkiddo.raop.ISpeakerListener;
import org.dyndns.jkiddo.raop.server.IPlayingInformation;
import org.dyndns.jkiddo.raop.server.RAOPResourceWrapper;
import org.dyndns.jkiddo.service.daap.client.IClientSessionListener;
import org.dyndns.jkiddo.service.daap.server.HomeSharingResource;
import org.dyndns.jkiddo.service.daap.server.IMusicLibrary;
import org.dyndns.jkiddo.service.dacp.client.ITouchRemoteResource;
import org.dyndns.jkiddo.service.dacp.server.ITouchAbleServerResource;
import org.dyndns.jkiddo.service.dmap.CustomByteArrayProvider;
import org.dyndns.jkiddo.service.dmap.DMAPInterface;
import org.dyndns.jkiddo.service.dmap.MDNSResource;
import org.dyndns.jkiddo.service.dmap.Util;
import org.dyndns.jkiddo.service.dpap.server.IImageLibrary;
import org.dyndns.jkiddo.zeroconf.IZeroconfManager;
import org.dyndns.jkiddo.zeroconf.ZeroconfManagerImpl;
import org.glassfish.jersey.server.ResourceConfig;
import org.glassfish.jersey.servlet.ServletContainer;
import org.h2.tools.Server;


public class JoliviaServer extends GuiceServletContextListener {

    private static final Logger logger = System.getLogger(JoliviaServer.class.getName());

    /**
     * system property, "false" doesn't start the h2 web console.
     * the console is open to the network and has no password
     */
    public static final String H2_CONSOLE = "jolivia.h2.console";

    /** system property, the sqlite file which keeps the paired remotes, ":memory:" for none. default is "db" */
    public static final String PAIRING_DB = "jolivia.pairing.db";

    private final Integer hostingPort;
    private final Integer pairingCode;
    private final Integer airplayPort;
    private final String name;
    private final IClientSessionListener clientSessionListener;
    //private ISpeakerListener speakerListener;
    private final IImageStoreReader imageStoreReader;
    private final IMusicStoreReader musicStoreReader;
    private final IPlayingInformation iplayingInformation;
    private final PasswordMethod passwordMethod;
    private static final String databaseUrl = "jdbc:h2:mem:test";

    private Injector injector;

    private final Server h2server;

    private final ZeroconfManagerImpl iZeroconfManager;

    private final HomeSharingResource homeSharing;

    public JoliviaServer(Integer port, Integer airplayPort, Integer pairingCode, String name, IClientSessionListener clientSessionListener, ISpeakerListener speakerListener, IImageStoreReader imageStoreReader, IMusicStoreReader musicStoreReader, IPlayingInformation iplayingInformation, PasswordMethod security, String appleUsername, String applePassword) throws Exception {
        super();
        System.setProperty("java.net.preferIPv4Stack", "true");
        System.setProperty("java.net.preferIPv6Addresses", "false");
        if (Boolean.parseBoolean(System.getProperty(H2_CONSOLE, "true"))) {
            h2server = Server.createWebServer("-webPort", "9123", "-webAllowOthers");
            h2server.start();
            logger.log(Level.INFO, "h2 web server started on port http://{0}:9123/", InetAddress.getLocalHost().getHostName());
            logger.log(Level.INFO, "log in with empty username and password");
            logger.log(Level.INFO, databaseUrl);
        } else {
            h2server = null;
        }

        this.hostingPort = port;
        this.pairingCode = pairingCode;
        this.airplayPort = airplayPort;
        this.name = name;
        this.passwordMethod = PasswordMethod.valueOf(security.toString());

        this.clientSessionListener = clientSessionListener;
        this.musicStoreReader = musicStoreReader;
        this.imageStoreReader = imageStoreReader;
        this.iplayingInformation = iplayingInformation;
        this.iZeroconfManager = new ZeroconfManagerImpl();
        if (!(Strings.isNullOrEmpty(appleUsername) && Strings.isNullOrEmpty(applePassword)))
            this.homeSharing = new HomeSharingResource(iZeroconfManager, this.hostingPort, this.name, appleUsername, applePassword);
        else
            this.homeSharing = null;
    }

    private ImmutableSet<MDNSResource> getMDNSResources() {
        Builder<MDNSResource> set = ImmutableSet.<MDNSResource>builder().add((MDNSResource) injector.getInstance(IImageLibrary.class)).add((MDNSResource) injector.getInstance(IMusicLibrary.class)).add((MDNSResource) injector.getInstance(ITouchRemoteResource.class)).add((MDNSResource) injector.getInstance(ITouchAbleServerResource.class));
        if (airplayPort != 0)
            set.add(injector.getInstance(RAOPResourceWrapper.class));
        if (homeSharing != null)
            return set.add(homeSharing).build();
        else
            return set.build();
    }

    public void reRegister() {
        try {
            for (MDNSResource r : getMDNSResources()) {
                r.register();
            }
        } catch (IOException e) {
            logger.log(Level.ERROR, e.getMessage(), e);
        }
    }

    @Override
    protected Injector getInjector() {
        this.injector = Guice.createInjector(new AbstractModule() {

                                                 @Override
                                                 protected void configure() {
                                                     bind(IZeroconfManager.class).toInstance(iZeroconfManager);
                                                     bind(JoliviaExceptionMapper.class);
                                                     bind(DMAPInterface.class).asEagerSingleton();
                                                     bind(String.class).annotatedWith(Names.named(Util.APPLICATION_NAME)).toInstance(name);
                                                 }

                                             },
                new DPAPModule(hostingPort, imageStoreReader),
                new DAAPModule(passwordMethod, musicStoreReader, hostingPort),
                new DACPModule(pairingCode, hostingPort, System.getProperty(PAIRING_DB, "db"), clientSessionListener),
                new AbstractModule() {

                    @Override
                    protected void configure() {
                        //bind(RemoteSpeakerDiscoverer.class).asEagerSingleton();
                        //bind(ISpeakerListener.class).toInstance(speakerListener);
                    }
                },
                airplayPort != 0 ? new RAOPModule(iplayingInformation, airplayPort) : Modules.EMPTY_MODULE,
                new ServletModule() {

                    @Override
                    protected void configureServlets() {
                        bind(CustomByteArrayProvider.class);
                        filter("/*").through(ProxyFilter.class);
                        serve("/*").with(JerseyContainer.class);
                    }
                });
        return injector;
    }

    /**
     * Jersey servlet serving the JAX-RS resources and providers managed by Guice
     */
    @Singleton
    static class JerseyContainer extends ServletContainer {

        @Inject
        JerseyContainer(Injector injector) {
            super(new ResourceConfig()
                    .register(injector.getInstance(DMAPInterface.class))
                    .register(injector.getInstance(JoliviaExceptionMapper.class))
                    .register(injector.getInstance(CustomByteArrayProvider.class)));
        }
    }

    @Override
    public void contextDestroyed(ServletContextEvent servletContextEvent) {
        if (h2server != null)
            h2server.stop();
        for (MDNSResource r : getMDNSResources()) {
            r.deRegister();
        }
        injector.getInstance(IZeroconfManager.class).unregisterAllServices();
        try {
            injector.getInstance(IZeroconfManager.class).close();
        } catch (IOException e) {
            logger.log(Level.ERROR, e.getMessage(), e);
        }
        super.contextDestroyed(servletContextEvent);
    }
}
