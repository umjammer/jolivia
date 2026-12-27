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

import org.dyndns.jkiddo.logic.interfaces.IMusicStoreReader;
import org.dyndns.jkiddo.logic.interfaces.StoreReaders;


public final class JoliviaMainer {

    private static final Logger logger = System.getLogger(JoliviaMainer.class.getName());

    private JoliviaMainer() throws InstantiationException {
        throw new InstantiationException("This class is not created for instantiation");
    }

    public static void main(String[] args) throws UnknownHostException {

        System.setProperty("java.net.preferIPv4Stack", "true"); // TODO here is too late

        try {
            // selected by the system property "jolivia.musicStoreReader"
            IMusicStoreReader reader = StoreReaders.music();
            Jolivia.JoliviaBuilder builder = new Jolivia.JoliviaBuilder().name(reader.getName())
//					.homeSharing("someuser", "somepass")
//					.security(PasswordMethod.NO_PASSWORD, SecurityScheme.BASIC)
                    .port(4000).airplayPort(5001).pairingCode(2337).musicStoreReader(reader);
            // images are shared only when a reader is specified
            if (System.getProperty(StoreReaders.IMAGE) != null)
                builder.imageStoreReader(StoreReaders.image());
            builder.build().start();

        } catch (Exception e) {
            logger.log(Level.ERROR, e.getMessage(), e);
        }
    }
}
