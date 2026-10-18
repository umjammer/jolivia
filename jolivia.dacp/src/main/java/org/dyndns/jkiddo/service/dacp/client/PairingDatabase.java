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

package org.dyndns.jkiddo.service.dacp.client;

import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;

import com.google.common.base.Preconditions;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.inject.Singleton;
import org.dyndns.jkiddo.service.dmap.Util;
import org.jdbi.v3.core.Jdbi;
import org.jdbi.v3.sqlobject.SqlObjectPlugin;
import org.jdbi.v3.sqlobject.customizer.Bind;
import org.jdbi.v3.sqlobject.statement.SqlQuery;
import org.jdbi.v3.sqlobject.statement.SqlUpdate;


@Singleton
public class PairingDatabase implements IPairingDatabase {

    public static final String NAME_OF_DB = "NAME_OF_DB";

    private final String serviceguid = Util.toHex(new StringBuilder("Jolivia!").reverse().toString().getBytes(StandardCharsets.UTF_8));
    private final String randomPairCode = Util.toHex("Jolivia!".getBytes(StandardCharsets.UTF_8));

    private final Jdbi dbi;
    private final PairingDatabaseCommands dbHandler;

    private final static String TABLE_PAIR = "pairing";
    private final static String FIELD_PAIR_SERVICENAME = "servicename";
    private final static String FIELD_PAIR_GUID = "guid";
    private final static String KEY_PAIRING_CODE = "pair";
    private final static String KEY_SERVICE_GUID = "serviceguid";

    @Inject
    public PairingDatabase(@Named(NAME_OF_DB) String name) throws UnsupportedEncodingException, ClassNotFoundException {
        Class.forName("org.sqlite.JDBC");
        dbi = Jdbi.create("jdbc:sqlite:" + name).installPlugin(new SqlObjectPlugin());
        dbHandler = dbi.open().attach(PairingDatabaseCommands.class);
        dbHandler.createTable();

        // assert random pair code
        Preconditions.checkState(randomPairCode.length() == 16, "Random paircode did not match expected length");
        dbHandler.updateEntry(KEY_PAIRING_CODE, randomPairCode);

        // assert the guid that uniquely identifies this remote
        Preconditions.checkState(serviceguid.length() == 16, "Service GUID did not match expected length");
        dbHandler.updateEntry(KEY_SERVICE_GUID, serviceguid);
    }

    private interface PairingDatabaseCommands {

        @SqlUpdate("CREATE TABLE IF NOT EXISTS " + TABLE_PAIR + " (" + FIELD_PAIR_SERVICENAME + " text primary key, " + FIELD_PAIR_GUID + " text)")
        void createTable();

        @SqlUpdate("insert or replace into " + TABLE_PAIR + " (" + FIELD_PAIR_SERVICENAME + "," + FIELD_PAIR_GUID + ") VALUES (:" + FIELD_PAIR_SERVICENAME + ", :" + FIELD_PAIR_GUID + ")")
        void updateEntry(@Bind(FIELD_PAIR_SERVICENAME) String serviceName,
                         @Bind(FIELD_PAIR_GUID) String guid);

        @SqlQuery("select " + FIELD_PAIR_GUID + " from " + TABLE_PAIR + " where " + FIELD_PAIR_SERVICENAME + " = :" + FIELD_PAIR_SERVICENAME)
        String getCode(@Bind(FIELD_PAIR_SERVICENAME) String servicename);
    }

    @Override
    public String findCode(String serviceName) {
        return dbHandler.getCode(serviceName);
    }

    @Override
    public void updateCode(String serviceName, String guid) {
        dbHandler.updateEntry(serviceName, guid);
    }

    @Override
    public String getPairCode() {
        return findCode(KEY_PAIRING_CODE);
    }

    @Override
    public String getServiceGuid() {
        return findCode(KEY_SERVICE_GUID);
    }
}
