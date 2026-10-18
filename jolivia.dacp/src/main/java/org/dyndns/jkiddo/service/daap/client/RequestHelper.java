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
/*
 TunesRemote+ - http://code.google.com/p/tunesremote-plus/

 Copyright (C) 2008 Jeffrey Sharkey, http://jsharkey.org/
 Copyright (C) 2010 TunesRemote+, http://code.google.com/p/tunesremote-plus/

 This program is free software: you can redistribute it and/or modify
 it under the terms of the GNU General Public License as published by
 the Free Software Foundation, either version 3 of the License, or
 (at your option) any later version.

 This program is distributed in the hope that it will be useful,
 but WITHOUT ANY WARRANTY; without even the implied warranty of
 MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 GNU General Public License for more details.

 You should have received a copy of the GNU General Public License
 along with this program.  If not, see <http://www.gnu.org/licenses/>.

 The Initial Developer of the Original Code is Jeffrey Sharkey.
 Portions created by Jeffrey Sharkey are
 Copyright (C) 2008. Jeffrey Sharkey, http://jsharkey.org/
 All Rights Reserved.
 */

package org.dyndns.jkiddo.service.daap.client;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.zip.GZIPInputStream;
import java.util.zip.Inflater;
import java.util.zip.InflaterInputStream;

import com.google.common.io.Closeables;
import org.dyndns.jkiddo.dmp.DmapInputStream;
import org.dyndns.jkiddo.dmp.chunks.Chunk;


public final class RequestHelper {

    private static final int CONNECT_TIMEOUT = 10000;
    private static final int READ_TIMEOUT = 0; // Infinite

    private static final Logger logger = System.getLogger(RequestHelper.class.getName());

    private RequestHelper() throws InstantiationException {
        throw new InstantiationException("This class is not created for instantiation");
    }

    public static byte[] requestBitmap(String remote) throws Exception {
        return request(remote, false);
    }

    public static void dispatch(String remoteUrl) throws Exception {
        request(remoteUrl, false);
    }

    public static <T extends Chunk> T requestParsed(String url, boolean keepalive) throws Exception {
        return requestParsed(url, keepalive, false);
    }

    public static <T extends Chunk> T requestParsed(String url) throws Exception {
        return requestParsed(url, false);
    }

    @SuppressWarnings("unchecked")
    public static <T extends Chunk> T requestParsed(String url, boolean keepalive, boolean specialCaseProtocolViolation) throws Exception {
        logger.log(Level.DEBUG, url);
        DmapInputStream inputStream = new DmapInputStream(new ByteArrayInputStream(request(url, keepalive)), specialCaseProtocolViolation);
        Chunk chunk = inputStream.getChunk();
        Closeables.close(inputStream, true);
        return (T) chunk;
    }

    public static byte[] requestPost(String remoteUrl, byte[] content) throws Exception {
        byte[] buffer = new byte[1024];
        HttpURLConnection connection = (HttpURLConnection) URI.create(remoteUrl).toURL().openConnection();
        connection.setRequestMethod("POST");
        connection.setDoOutput(true);
        connection.getOutputStream().write(content);
        connection.connect();

        if (connection.getResponseCode() >= HttpURLConnection.HTTP_UNAUTHORIZED)
            throw new Exception("HTTP Error Response Code: " + connection.getResponseCode());

        // obtain the encoding returned by the server
        String encoding = connection.getContentEncoding();

        InputStream inputStream = null;

        // create the appropriate stream wrapper based on the encoding type
        if (encoding != null && encoding.equalsIgnoreCase("gzip")) {
            inputStream = new GZIPInputStream(connection.getInputStream());
        } else if (encoding != null && encoding.equalsIgnoreCase("deflate")) {
            inputStream = new InflaterInputStream(connection.getInputStream(), new Inflater(true));
        } else {
            inputStream = connection.getInputStream();
        }

        ByteArrayOutputStream os = new ByteArrayOutputStream();
        try {
            int bytesRead;
            while ((bytesRead = inputStream.read(buffer)) != -1) {
                os.write(buffer, 0, bytesRead);
            }
        } finally {
            os.flush();
            os.close();
            if (inputStream != null) {
                inputStream.close();
            }
        }

        return os.toByteArray();
    }

    /**
     * Performs the HTTP request and gathers the response from the server. The gzip and deflate headers are sent in case the server can respond with compressed answers saving network bandwidth and speeding up responses.
     * <p>
     *
     * @param remoteUrl the HTTP URL to connect to
     * @param keepalive true if keepalive false if not
     * @return a byte array containing the HTTPResponse
     * @throws Exception if any error occurs
     */
    private static byte[] request(String remoteUrl, boolean keepalive) throws Exception {
        logger.log(Level.DEBUG, "started request(remote={0})", remoteUrl);

        byte[] buffer = new byte[1024];

        HttpURLConnection connection = (HttpURLConnection) URI.create(remoteUrl).toURL().openConnection();
        connection.setAllowUserInteraction(false);

        // Carefull either Client-DAAP or Client-DPAP
        // iTunes
        {
            connection.setRequestProperty("Viewer-Only-Client", "1");
            connection.setRequestProperty("Client-iTunes-Sharing-Version", "3.10");
            connection.setRequestProperty("Client-DAAP-Version", "3.12");
            connection.setRequestProperty("Accept-Encoding", "gzip, deflate");
            connection.setRequestProperty("User-Agent", "Remote/813");
        }

        // connection.setRequestProperty("Host", "192.168.1.75");

        // iPhoto
        {
            //connection.setRequestProperty("Client-DPAP-Version", "1.1");
            //connection.setRequestProperty("User-Agent", "iPhoto/9.4.3  (Macintosh; N; PPC)");
        }

        connection.setReadTimeout(READ_TIMEOUT);
        if (!keepalive) {
            connection.setConnectTimeout(CONNECT_TIMEOUT);
        }
        connection.connect();

        if (connection.getResponseCode() >= HttpURLConnection.HTTP_UNAUTHORIZED)
            throw new Exception("HTTP Error Response Code: " + connection.getResponseCode());

        // obtain the encoding returned by the server
        String encoding = connection.getContentEncoding();

        InputStream inputStream = null;

        // create the appropriate stream wrapper based on the encoding type
        if (encoding != null && encoding.equalsIgnoreCase("gzip")) {
            inputStream = new GZIPInputStream(connection.getInputStream());
        } else if (encoding != null && encoding.equalsIgnoreCase("deflate")) {
            inputStream = new InflaterInputStream(connection.getInputStream(), new Inflater(true));
        } else {
            inputStream = connection.getInputStream();
        }

        ByteArrayOutputStream os = new ByteArrayOutputStream();
        try {
            int bytesRead;
            while ((bytesRead = inputStream.read(buffer)) != -1) {
                os.write(buffer, 0, bytesRead);
            }
        } finally {
            os.flush();
            os.close();
            if (inputStream != null) {
                inputStream.close();
            }
        }

        return os.toByteArray();
    }

    /**
     * URL encode a string escaping single quotes first.
     * <p>
     *
     * @param input the string to encode
     * @return the URL encoded string value
     */
    public static String escapeUrlString(String input) {
        String encoded = "";
        encoded = URLEncoder.encode(input, StandardCharsets.UTF_8);
        encoded = encoded.replaceAll("\\+", "%20");
        encoded = encoded.replace("%27", "%5C'");
        return encoded;
    }
}
