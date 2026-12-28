package org.dyndns.jkiddo;

import java.awt.AWTException;
import java.awt.BorderLayout;
import java.awt.Button;
import java.awt.Dialog;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.MenuItem;
import java.awt.PopupMenu;
import java.awt.SystemTray;
import java.awt.TextArea;
import java.awt.TrayIcon;
import java.awt.image.BufferedImage;
import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.net.URI;
import java.net.URL;
import java.util.Collection;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import javax.swing.ImageIcon;
import javax.swing.JFrame;
import javax.swing.JLabel;

import com.google.common.base.Preconditions;
import com.google.inject.servlet.GuiceFilter;
import jakarta.servlet.DispatcherType;
import org.dyndns.jkiddo.Jolivia.JoliviaBuilder.SecurityScheme;
import org.dyndns.jkiddo.dmap.chunks.audio.SongAlbum;
import org.dyndns.jkiddo.dmap.chunks.audio.SongArtist;
import org.dyndns.jkiddo.dmp.chunks.media.AuthenticationMethod.PasswordMethod;
import org.dyndns.jkiddo.dmp.chunks.media.ItemName;
import org.dyndns.jkiddo.dmp.chunks.media.Listing;
import org.dyndns.jkiddo.dmp.chunks.media.ListingItem;
import org.dyndns.jkiddo.dmp.model.MediaItem;
import org.dyndns.jkiddo.dmp.util.DmapUtil;
import org.dyndns.jkiddo.guice.JoliviaServer;
import org.dyndns.jkiddo.jetty.DmapConnectionFactory;
import org.dyndns.jkiddo.logic.interfaces.IImageStoreReader;
import org.dyndns.jkiddo.logic.interfaces.IMusicStoreReader;
import org.dyndns.jkiddo.raop.ISpeakerListener;
import org.dyndns.jkiddo.raop.server.IPlayingInformation;
import org.dyndns.jkiddo.service.daap.client.IClientSessionListener;
import org.dyndns.jkiddo.service.daap.client.Session;
import org.eclipse.jetty.ee11.servlet.DefaultServlet;
import org.eclipse.jetty.ee11.servlet.ServletContextHandler;
import org.eclipse.jetty.ee11.servlet.security.ConstraintMapping;
import org.eclipse.jetty.ee11.servlet.security.ConstraintSecurityHandler;
import org.eclipse.jetty.security.Authenticator;
import org.eclipse.jetty.security.Constraint;
import org.eclipse.jetty.security.HashLoginService;
import org.eclipse.jetty.security.SecurityHandler;
import org.eclipse.jetty.security.UserStore;
import org.eclipse.jetty.security.authentication.BasicAuthenticator;
import org.eclipse.jetty.security.authentication.DigestAuthenticator;
import org.eclipse.jetty.server.Connector;
import org.eclipse.jetty.server.Server;
import org.eclipse.jetty.server.ServerConnector;
import org.eclipse.jetty.util.security.Credential;


public class Jolivia {

    private static final Logger logger = System.getLogger(Jolivia.class.getName());

    /** system property, "false" doesn't show the icon in the system tray. default is "true" */
    public static final String TRAY = "jolivia.tray";

    private static final String AboutMessage = "Use it only to be disruptive";

    public static class JoliviaBuilder {

        private Integer port = 3689;
        private Integer airplayPort = 5000;
        private Integer pairingCode = 1337;
        private String name = "Jolivia";
        private ISpeakerListener speakerListener;
        private IClientSessionListener clientSessionListener = new DefaultClientSessionListener();
        private IMusicStoreReader musicStoreReader = new IMusicStoreReader() {

            @Override
            public void readTunesMemoryOptimized(Listing listing, Map<Long, String> map) throws Exception {
            }

            @Override
            public Collection<MediaItem> readTunes() throws Exception {
                return null;
            }

            @Override
            public URI getTune(String tuneIdentifier) throws Exception {
                return null;
            }
        };
        private IImageStoreReader imageStoreReader = new IImageStoreReader() {

            @Override
            public Set<IImageItem> readImages() throws Exception {
                return null;
            }

            @Override
            public byte[] getImageThumb(IImageItem image) throws Exception {
                return null;
            }

            @Override
            public URI getImage(IImageItem image) throws Exception {
                return null;
            }
        };
        private IPlayingInformation iplayingInformation = new DefaultIPlayingInformation();
        private PasswordMethod security = PasswordMethod.NO_PASSWORD;
        private SecurityScheme scheme;
        private String appleUsername;
        private String applePassword;

        public JoliviaBuilder port(int port) {
            this.port = port;
            return this;
        }

        public JoliviaBuilder homeSharing(String appleUsername, String applePassword) {
            this.appleUsername = appleUsername;
            this.applePassword = applePassword;
            return this;
        }

        public JoliviaBuilder pairingCode(int pairingCode) {
            this.pairingCode = pairingCode;
            return this;
        }

        /** @param airplayPort 0 for no AirPlay receiver */
        public JoliviaBuilder airplayPort(int airplayPort) {
            this.airplayPort = airplayPort;
            return this;
        }

        public JoliviaBuilder name(String name) {
            this.name = name;
            return this;
        }

        public enum SecurityScheme {
            DIGEST, BASIC
        }

        public JoliviaBuilder security(PasswordMethod security, SecurityScheme scheme) {
            this.scheme = scheme;
            this.security = security;
            return this;
        }

        public JoliviaBuilder musicStoreReader(IMusicStoreReader musicStoreReader) {
            this.musicStoreReader = musicStoreReader;
            return this;
        }

        public JoliviaBuilder imageStoreReader(IImageStoreReader imageStoreReader) {
            this.imageStoreReader = imageStoreReader;
            return this;
        }

        public JoliviaBuilder playingInformation(IPlayingInformation iplayingInformation) {
            this.iplayingInformation = iplayingInformation;
            return this;
        }

        public JoliviaBuilder clientSessionListener(IClientSessionListener clientSessionListener) {
            this.clientSessionListener = clientSessionListener;
            return this;
        }

        public Jolivia build() throws Exception {
            return new Jolivia(this);
        }

        static class DefaultClientSessionListener implements IClientSessionListener {

            private Session session;

            public DefaultClientSessionListener() {
            }

            @Override
            public void registerNewSession(Session session) throws Exception {
                this.session = session;
            }

            @Override
            public void tearDownSession(String server, int port) {
                try {
                    session.logout();
                } catch (Exception e) {
                    logger.log(Level.ERROR, e.getMessage(), e);
                }
            }
        }

        static class DefaultIPlayingInformation implements IPlayingInformation {

            private final JFrame frame;
            private final JLabel label;

            public DefaultIPlayingInformation() {
                frame = new JFrame("Cover");
                label = new JLabel();
                frame.getContentPane().add(label, BorderLayout.CENTER);
                frame.pack();
                frame.setVisible(false);
            }

            @Override
            public void notify(BufferedImage image) {
                try {
                    ImageIcon icon = new ImageIcon(image);
                    label.setIcon(icon);
                    frame.pack();
                    frame.setSize(icon.getIconWidth(), icon.getIconHeight());
                    frame.setVisible(true);
                } catch (Exception e) {
                    logger.log(Level.DEBUG, e.getMessage(), e);
                }
            }

            @Override
            public void notify(ListingItem listingItem) {
                String title = listingItem.getSpecificChunk(ItemName.class).getValue();
                String artist = listingItem.getSpecificChunk(SongArtist.class).getValue();
                String album = listingItem.getSpecificChunk(SongAlbum.class).getValue();
                frame.setTitle("Playing: " + title + " - " + album + " - " + artist);
            }
        }
    }

    private final JoliviaServer joliviaServer;
    private final Server server;

    private Jolivia(JoliviaBuilder builder) throws Exception {
        if (Boolean.parseBoolean(System.getProperty(TRAY, "true")) && SystemTray.isSupported()) buildUI();

        Preconditions.checkArgument(!(builder.pairingCode > 9999 || builder.pairingCode < 0),
                "Pairingcode must be expressed within 4 ciphers");
        logger.log(Level.INFO, "Starting {0} on port {1}", builder.name, builder.port);
        server = new Server(builder.port);

        ServerConnector dmapConnector = new ServerConnector(server, new DmapConnectionFactory());
        dmapConnector.setPort(builder.port);
        server.setConnectors(new Connector[] {dmapConnector});

        // Guice
        ServletContextHandler sch = new ServletContextHandler("/");
        server.setHandler(sch);
        joliviaServer = new JoliviaServer(builder.port, builder.airplayPort, builder.pairingCode, builder.name,
                builder.clientSessionListener, builder.speakerListener, builder.imageStoreReader,
                builder.musicStoreReader, builder.iplayingInformation, builder.security, builder.appleUsername,
                builder.applePassword);
        sch.addEventListener(joliviaServer);
        sch.addFilter(GuiceFilter.class, "/*", EnumSet.of(DispatcherType.REQUEST));

        String username;
        if (builder.security == PasswordMethod.PASSWORD)
            username = DmapUtil.DEFAULT_USER;
        else
            username = "user";
        final String password = "password";

        if (builder.scheme == SecurityScheme.BASIC)
            sch.setSecurityHandler(
                    getSecurityHandler(username, password, DmapUtil.DAAP_REALM, new BasicAuthenticator()));
        if (builder.scheme == SecurityScheme.DIGEST)
            sch.setSecurityHandler(
                    getSecurityHandler(username, password, DmapUtil.DAAP_REALM, new DigestAuthenticator()));
        sch.addServlet(DefaultServlet.class, "/");

        logger.log(Level.INFO, "{0} started", builder.name);
    }

    public void start() throws Exception {
        server.start();
        // as a string, a number is formatted like "4,000"
        logger.log(Level.INFO, "port {0} is opened", String.valueOf(((ServerConnector) server.getConnectors()[0]).getLocalPort()));
    }

    public void stop() throws Exception {
        server.stop(); // destroys the context of joliviaServer
    }

    public void reRegister() {
        this.joliviaServer.reRegister();
    }

    private SecurityHandler getSecurityHandler(String username, String password, String realm,
                                               Authenticator authenticator) {

        UserStore userStore = new UserStore();
        userStore.addUser(username, Credential.getCredential(password), new String[] {"user"});
        HashLoginService loginService = new HashLoginService(realm);
        loginService.setUserStore(userStore);

        Constraint.Builder globalConstraintBuilder = new Constraint.Builder();
        if (BasicAuthenticator.class.equals(authenticator.getClass()))
            globalConstraintBuilder.name(Authenticator.BASIC_AUTH);
        if (DigestAuthenticator.class.equals(authenticator.getClass()))
            globalConstraintBuilder.name(Authenticator.DIGEST_AUTH);
        Constraint globalConstraint = globalConstraintBuilder.roles("user").build();

        ConstraintMapping globalConstraintMapping = new ConstraintMapping();
        globalConstraintMapping.setConstraint(globalConstraint);
        globalConstraintMapping.setPathSpec("/*");

        ConstraintSecurityHandler csh = new ConstraintSecurityHandler();
        csh.setAuthenticator(authenticator);
        csh.setRealmName(realm);
        csh.addConstraintMapping(globalConstraintMapping);
        csh.addConstraintMapping(createRelaxation("/server-info"));
        csh.addConstraintMapping(createRelaxation("/logout"));
        // Following is a hack! It should state /databases/*/items/* instead -
        // however, that cannot be used.
        csh.addConstraintMapping(createRelaxation("/databases/*"));
        csh.setLoginService(loginService);

        return csh;
    }

    private static ConstraintMapping createRelaxation(String pathSpec) {
        ConstraintMapping constraintMapping = new ConstraintMapping();
        constraintMapping.setConstraint(Constraint.ALLOWED);
        constraintMapping.setPathSpec(pathSpec);
        return constraintMapping;
    }

    private void buildUI() throws AWTException {

        // Create about dialog
        Dialog aboutDialog = new Dialog((Dialog) null);
        GridBagLayout aboutLayout = new GridBagLayout();
        aboutDialog.setLayout(aboutLayout);
        aboutDialog.setVisible(false);
        aboutDialog.setTitle("About Jolivia");
        aboutDialog.setResizable(false);
        {
            // Message
            TextArea title = new TextArea(AboutMessage.split("\n").length + 1, 64);
            title.setText(AboutMessage);
            title.setEditable(false);
            GridBagConstraints titleConstraints = new GridBagConstraints();
            titleConstraints.gridx = 1;
            titleConstraints.gridy = 1;
            titleConstraints.fill = GridBagConstraints.HORIZONTAL;
            titleConstraints.insets = new Insets(0, 0, 0, 0);
            aboutLayout.setConstraints(title, titleConstraints);
            aboutDialog.add(title);
        }
        {
            // Done button
            Button aboutDoneButton = new Button("Done");
            aboutDoneButton.addActionListener(evt -> aboutDialog.setVisible(false));
            GridBagConstraints aboutDoneConstraints = new GridBagConstraints();
            aboutDoneConstraints.gridx = 1;
            aboutDoneConstraints.gridy = 2;
            aboutDoneConstraints.anchor = GridBagConstraints.PAGE_END;
            aboutDoneConstraints.fill = GridBagConstraints.NONE;
            aboutDoneConstraints.insets = new Insets(0, 0, 0, 0);
            aboutLayout.setConstraints(aboutDoneButton, aboutDoneConstraints);
            aboutDialog.add(aboutDoneButton);
        }
        aboutDialog.setVisible(false);
        aboutDialog.setLocationByPlatform(true);
        aboutDialog.pack();

        // Create tray icon
        URL trayIconUrl = Thread.currentThread().getContextClassLoader().getResource("Ceres.png");
        TrayIcon trayIcon1 = new TrayIcon(new ImageIcon(trayIconUrl, "AirReceiver").getImage());
        trayIcon1.setToolTip("Jolivia");
        trayIcon1.setImageAutoSize(true);
        PopupMenu popupMenu = new PopupMenu();
        MenuItem aboutMenuItem = new MenuItem("About");
        aboutMenuItem.addActionListener(evt -> {
            aboutDialog.setLocationByPlatform(true);
            aboutDialog.setVisible(true);
        });
        popupMenu.add(aboutMenuItem);
        MenuItem exitMenuItem = new MenuItem("Quit");
        exitMenuItem.addActionListener(evt -> {
            try {
                onShutdown();
            } catch (Exception e) {
                logger.log(Level.INFO, e.getMessage(), e);
            }
            System.exit(0);
        });
        popupMenu.add(exitMenuItem);
        trayIcon1.setPopupMenu(popupMenu);
        SystemTray.getSystemTray().add(trayIcon1);

        //trayIcon1.displayMessage("sldkjfsldkfj", "æslkfædslkf", MessageType.INFO);
    }

    protected void onShutdown() throws Exception {
        stop();
    }
}
