package org.dyndns.jkiddo;

import java.awt.Button;
import java.awt.Dialog;
import java.awt.EventQueue;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.MenuItem;
import java.awt.PopupMenu;
import java.awt.SystemTray;
import java.awt.TextArea;
import java.awt.TrayIcon;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.ItemEvent;
import java.awt.event.ItemListener;
import java.io.File;
import java.io.IOException;
import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.UIManager;
import javax.swing.UIManager.LookAndFeelInfo;

import com.google.gdata.util.ServiceException;
import org.dyndns.jkiddo.logic.desk.DeskMusicStoreReader;
import org.dyndns.jkiddo.logic.desk.GoogleStoreReader;
import org.dyndns.jkiddo.logic.interfaces.IMusicStoreReader;


public class Window {

    private static final String AboutMessage = """
               * Jolivia *
            
            Copyright (c) 2013 Jens Kristian Villadsen
            
            Jolivia is free software: you can redistribute it and/or modify
            it under the terms of the GNU General Public License as published by
            the Free Software Foundation, either version 3 of the License, or
            (at your option) any later version.
            
            didms is distributed\
             in the hope that it will be useful,
            but WITHOUT ANY WARRANTY; without \
            even the implied warranty of
            MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. \
            See the
            GNU General Public License for more details.
            
            You should have received \
            a copy of the GNU General Public License
            along with didms.  If not, see <http://www.gnu.org/licenses/>.
            
            """;

    private static final Logger logger = System.getLogger(Window.class.getName());

    private final JFrame mainFormJolivia;
    private final JTextField txtUsername = new JTextField();
    private final JPasswordField pwdPassword = new JPasswordField();
    private final JTextField textField;
    private final JButton btnNewButton;
    private final JFileChooser fc;
    private final JButton btnNewButton_1;
    private final JCheckBox chckbxUseGoogleMusic;
    private final ExecutorService executor;
    private File path = new File(System.getProperty("user.home"), "/Music/1");
    private Jolivia jolivia;
    private String androidId;

    /**
     * Create the application.
     *
     * @throws ServiceException
     * @throws IOException
     */
    public Window(String... args) throws IOException, ServiceException {
        if (args.length == 2) {
            txtUsername.setText(args[0]);
            pwdPassword.setText(args[1]);
            androidId = args[2];
            //new GReporter(args[0]);
        } else {
            //new GReporter("local version");
        }
        executor = Executors.newSingleThreadExecutor();
        fc = new JFileChooser(System.getProperty("user.home"));
        fc.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        mainFormJolivia = new JFrame();
        mainFormJolivia.setTitle("Jolivia");
        mainFormJolivia.setResizable(false);
        mainFormJolivia.setBounds(100, 100, 450, 258);
        mainFormJolivia.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        mainFormJolivia.getContentPane().setLayout(null);
        //mainFormJolivia.pack();
        mainFormJolivia.setVisible(true);

        chckbxUseGoogleMusic = new JCheckBox("Use Google Music as backend");
        chckbxUseGoogleMusic.addItemListener(new ItemListener() {
            public void itemStateChanged(ItemEvent e) {
                if (e.getStateChange() == ItemEvent.DESELECTED) {
                    txtUsername.setEnabled(false);
                    pwdPassword.setEnabled(false);
                    btnNewButton.setEnabled(true);
                    textField.setEnabled(true);
                } else if (e.getStateChange() == ItemEvent.SELECTED) {
                    txtUsername.setEnabled(true);
                    pwdPassword.setEnabled(true);
                    btnNewButton.setEnabled(false);
                    textField.setEnabled(false);
                }
            }
        });
        chckbxUseGoogleMusic.setBounds(21, 22, 200, 18);
        mainFormJolivia.getContentPane().add(chckbxUseGoogleMusic);

        txtUsername.setEnabled(false);
        txtUsername.setToolTipText("Username");
        txtUsername.setBounds(87, 52, 122, 28);
        mainFormJolivia.getContentPane().add(txtUsername);
        txtUsername.setColumns(10);

        pwdPassword.setEnabled(false);
        pwdPassword.setToolTipText("Password");
        pwdPassword.setBounds(87, 80, 122, 28);
        mainFormJolivia.getContentPane().add(pwdPassword);

        JLabel lblNewLabel = new JLabel("Username:");
        lblNewLabel.setBounds(6, 58, 69, 16);
        mainFormJolivia.getContentPane().add(lblNewLabel);

        JLabel lblNewLabel_1 = new JLabel("Password:");
        lblNewLabel_1.setBounds(6, 86, 69, 16);
        mainFormJolivia.getContentPane().add(lblNewLabel_1);

        btnNewButton = new JButton("Select path");
        btnNewButton.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                int returnVal = fc.showDialog(mainFormJolivia, "Here");
                if (returnVal == JFileChooser.APPROVE_OPTION) {
                    path = fc.getSelectedFile();
                    textField.setText(path.getAbsolutePath());
                }
            }
        });
        btnNewButton.setBounds(87, 120, 122, 28);
        mainFormJolivia.getContentPane().add(btnNewButton);

        textField = new JTextField();
        textField.setEditable(false);
        textField.setBounds(87, 150, 315, 28);
        mainFormJolivia.getContentPane().add(textField);
        textField.setColumns(10);
        textField.setText(path.getAbsolutePath());

        JLabel lblPath = new JLabel("Path:");
        lblPath.setBounds(47, 156, 28, 16);
        mainFormJolivia.getContentPane().add(lblPath);

        btnNewButton_1 = new JButton("AWESOMENESS!");
        btnNewButton_1.addActionListener(actionEvent -> {
            if (jolivia != null) {
                jolivia.reRegister();
                return;
            }

            btnNewButton_1.setText("Publishing to all networks");
            btnNewButton_1.setEnabled(false);
            txtUsername.setEnabled(false);
            pwdPassword.setEnabled(false);
            btnNewButton.setEnabled(false);
            textField.setEnabled(false);
            chckbxUseGoogleMusic.setEnabled(false);
            executor.execute(() -> {
                try {
                    IMusicStoreReader reader;
                    if (chckbxUseGoogleMusic.isSelected()) {
                        reader = new GoogleStoreReader(txtUsername.getText(), new String(pwdPassword.getPassword()), androidId);
//								new GReporter(txtUsername.getText());
                    } else {
                        reader = new DeskMusicStoreReader(path);
//								new GReporter("local version");
                    }
                    jolivia = new Jolivia.JoliviaBuilder().port(4000).pairingCode(1337).musicStoreReader(reader).build();
                    jolivia.start();
                    btnNewButton_1.setText("Reregister to networks");
                    btnNewButton_1.setEnabled(true);
//                } catch (InvalidCredentialsException ice) {
//                    JOptionPane.showMessageDialog(mainFormJolivia, "Don't! - Do it more right ..." + ice.getMessage());
//                    resetGuiState();
				} catch (Exception e) {
                    logger.log(Level.ERROR, e.getMessage(), e);
                    onShutdown();
                }
            });
        });
        btnNewButton_1.setBounds(87, 184, 315, 34);
        mainFormJolivia.getContentPane().add(btnNewButton_1);
        setupGui();
    }

    /**
     * Launch the application.
     */
    public static void main(String[] args) {
        EventQueue.invokeLater(() -> {
            try {
                for (LookAndFeelInfo info : UIManager.getInstalledLookAndFeels()) {
                    if ("Nimbus".equals(info.getName())) {
                        UIManager.setLookAndFeel(info.getClassName());
                        break;
                    }
                }
                new Window(args);
            } catch (Exception e) {
                logger.log(Level.ERROR, e.getMessage(), e);
            }
        });
    }

    private void resetGuiState() {
        btnNewButton_1.setText("AWESOMENESS!");
        btnNewButton_1.setEnabled(true);
        txtUsername.setEnabled(true);
        pwdPassword.setEnabled(true);
        chckbxUseGoogleMusic.setEnabled(true);
        btnNewButton.setEnabled(false);
        textField.setEnabled(false);
    }

    private void setupGui() {
//		Runtime.getRuntime().addShutdownHook(new Thread(this::onShutdown));

        try {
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
            URL trayIconUrl = Thread.currentThread().getContextClassLoader().getResource("icon_32.png");
            if (trayIconUrl == null) {
                throw new Exception("No image found");
            }
            TrayIcon trayIcon = new TrayIcon(new ImageIcon(trayIconUrl, "Jolivia").getImage());
            trayIcon.setToolTip("Jolivia");
            trayIcon.setImageAutoSize(true);
            PopupMenu popupMenu = new PopupMenu();
            MenuItem aboutMenuItem = new MenuItem("About");
            aboutMenuItem.addActionListener(evt -> {
                aboutDialog.setLocationByPlatform(true);
                aboutDialog.setVisible(true);
            });
            popupMenu.add(aboutMenuItem);
            MenuItem exitMenuItem = new MenuItem("Quit");
            exitMenuItem.addActionListener(evt -> onShutdown());
            popupMenu.add(exitMenuItem);
            trayIcon.setPopupMenu(popupMenu);
            SystemTray.getSystemTray().add(trayIcon);

            //logger.log(Level.INFO, "Running with GUI, created system tray icon and menu");
        } catch (Exception e) {
            logger.log(Level.ERROR, e.getMessage(), e);
        }
    }

    protected void onShutdown() {
        System.exit(0);
    }
}
