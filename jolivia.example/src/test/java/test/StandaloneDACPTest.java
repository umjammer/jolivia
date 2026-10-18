package test;

import java.util.EnumSet;

import com.google.inject.AbstractModule;
import com.google.inject.Guice;
import com.google.inject.Injector;
import com.google.inject.name.Names;
import jakarta.servlet.DispatcherType;
import org.dyndns.jkiddo.jetty.DmapConnector;
import org.dyndns.jkiddo.jetty.ProxyFilter;
import org.dyndns.jkiddo.service.daap.client.IClientSessionListener;
import org.dyndns.jkiddo.service.daap.client.PairedRemoteDiscoverer;
import org.dyndns.jkiddo.service.daap.client.Session;
import org.dyndns.jkiddo.service.daap.client.UnpairedRemoteCrawler;
import org.dyndns.jkiddo.service.dacp.client.IPairingDatabase;
import org.dyndns.jkiddo.service.dacp.client.ITouchRemoteResource;
import org.dyndns.jkiddo.service.dacp.client.PairingDatabase;
import org.dyndns.jkiddo.service.dacp.client.TouchRemoteResource;
import org.dyndns.jkiddo.service.dacp.server.ITouchAbleServerResource;
import org.dyndns.jkiddo.service.dacp.server.TouchAbleServerResource;
import org.dyndns.jkiddo.service.dmap.CustomByteArrayProvider;
import org.dyndns.jkiddo.service.dmap.Util;
import org.dyndns.jkiddo.zeroconf.IZeroconfManager;
import org.dyndns.jkiddo.zeroconf.ZeroconfManagerImpl;
import org.eclipse.jetty.ee11.servlet.ServletContextHandler;
import org.eclipse.jetty.ee11.servlet.ServletHolder;
import org.eclipse.jetty.server.Connector;
import org.eclipse.jetty.server.Server;
import org.glassfish.jersey.server.ResourceConfig;
import org.glassfish.jersey.servlet.ServletContainer;


public class StandaloneDACPTest {

    public static void main(String[] args) throws Exception {

        System.setProperty("java.net.preferIPv4Stack", "true");
        System.setProperty("java.net.preferIPv6Addresses", "false");

        final Integer pairingCode = 7666;
        final Integer hostingPort = 4321;
        final String DB_NAME = "someDBName";
        final String name = "myName";
        IClientSessionListener clientSessionListener = new IClientSessionListener() {

            @Override
            public void tearDownSession(String server, int port) {
                // TODO Auto-generated method stub

            }

            @Override
            public void registerNewSession(Session session) throws Exception {
                // TODO Auto-generated method stub
                System.out.println("New session started: " + session);
            }
        };

        Injector injector = Guice.createInjector(new AbstractModule() {
            @Override
            protected void configure() {
                bind(String.class).annotatedWith(Names.named(Util.APPLICATION_NAME)).toInstance(name);
                bind(Integer.class).annotatedWith(Names.named(TouchRemoteResource.DACP_CLIENT_PAIRING_CODE)).toInstance(pairingCode);
                bind(Integer.class).annotatedWith(Names.named(TouchRemoteResource.DACP_CLIENT_PORT_NAME)).toInstance(hostingPort);
                bind(Integer.class).annotatedWith(Names.named(TouchAbleServerResource.DACP_SERVER_PORT_NAME)).toInstance(hostingPort);
                bind(Integer.class).annotatedWith(Names.named(UnpairedRemoteCrawler.SERVICE_PORT_NAME)).toInstance(hostingPort);

                bind(IZeroconfManager.class).toInstance(new ZeroconfManagerImpl());
                bind(String.class).annotatedWith(Names.named(PairingDatabase.NAME_OF_DB)).toInstance(DB_NAME);
                bind(IPairingDatabase.class).to(PairingDatabase.class).asEagerSingleton();
                bind(PairedRemoteDiscoverer.class).asEagerSingleton();
//				bind(UnpairedRemoteCrawler.class).asEagerSingleton();
                bind(ITouchRemoteResource.class).to(TouchRemoteResource.class);
                bind(ITouchAbleServerResource.class).to(TouchAbleServerResource.class);
                bind(IClientSessionListener.class).toInstance(clientSessionListener);

                bind(SomeJerseyServlet.class).asEagerSingleton();

                bind(CustomByteArrayProvider.class);
            }
        });

        Server server = new Server(hostingPort);
        Connector dmapConnector = new DmapConnector(server);
        server.setConnectors(new Connector[] {dmapConnector});
        ServletContextHandler sch = new ServletContextHandler("/");
        server.setHandler(sch);
        sch.addFilter(ProxyFilter.class, "/*", EnumSet.of(DispatcherType.REQUEST));
        sch.addServlet(new ServletHolder(new ServletContainer(new ResourceConfig()
                .register(injector.getInstance(SomeJerseyServlet.class))
                .register(injector.getInstance(CustomByteArrayProvider.class)))), "/*");
        server.start();
        System.out.println();
    }
}
