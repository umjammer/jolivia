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

package org.dyndns.jkiddo;

import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.net.UnknownHostException;

import org.dyndns.jkiddo.logic.desk.YouTubeMusicStoreReader;
import org.dyndns.jkiddo.logic.interfaces.IMusicStoreReader;


public final class JoliviaMainer {

    private static final Logger logger = System.getLogger(JoliviaMainer.class.getName());

    private JoliviaMainer() throws InstantiationException {
        throw new InstantiationException("This class is not created for instantiation");
    }

    public static void main(String[] args) throws UnknownHostException {

        System.setProperty("java.net.preferIPv4Stack", "true"); // TODO here is too late

        try {
//            IMusicStoreReader reader = new DeskMusicStoreReader();
//            IMusicStoreReader reader = new GoogleStoreReader(args[0], args[1], args[2]);
            IMusicStoreReader reader = new YouTubeMusicStoreReader();
            new Jolivia.JoliviaBuilder().name("YouTube Music Library")
//					.homeSharing("someuser", "somepass")
//					.security(PasswordMethod.NO_PASSWORD, SecurityScheme.BASIC)
                    .port(4000).airplayPort(5001).pairingCode(2337).musicStoreReader(reader)
                    .build().start();

        } catch (Exception e) {
            logger.log(Level.ERROR, e.getMessage(), e);
        }
    }
}
