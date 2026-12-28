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

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.UnsupportedEncodingException;
import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.URL;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.Collections;
import java.util.UUID;
import java.util.zip.GZIPInputStream;
import java.util.zip.Inflater;
import java.util.zip.InflaterInputStream;

import com.dd.plist.NSDictionary;
import com.dd.plist.NSNumber;
import com.dd.plist.NSString;
import com.dd.plist.PropertyListParser;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.Response.ResponseBuilder;
import org.dyndns.jkiddo.NotImplementedException;
import org.dyndns.jkiddo.dmp.chunks.Chunk;
import org.dyndns.jkiddo.dmp.util.DmapUtil;


public class Util {

    public static final String APPLICATION_NAME = "APPLICATION_NAME";
    public static final String APPLICATION_X_DMAP_TAGGED = "application/x-dmap-tagged";
    private static final Logger logger = System.getLogger(Util.class.getName());

    private static final int PARTIAL_CONTENT = 206;

    public static Response buildResponse(Chunk chunk, String dmapKey, String dmapServiceName) throws IOException {
        byte[] binaryChunk = DmapUtil.serialize(chunk, false);
        return buildResponse(dmapKey, dmapServiceName).entity(binaryChunk).header(HttpHeaders.CONTENT_LENGTH, String.valueOf(binaryChunk.length)).build();// .header("Content-Encoding", "gzip").build();
    }

    /**
     * @param buffer the bytes to send, already cut out of the whole
     * @param position the position of the buffer in the whole
     * @param total the length of the whole
     */
    public static Response buildAudioResponse(byte[] buffer, long position, long total, String dmapKey, String dmapServiceName) {
        ResponseBuilder response = Response.ok().header("Accept-Ranges", "bytes").header(HttpHeaders.DATE, DmapUtil.now()).header(dmapKey, dmapServiceName).header(HttpHeaders.CONTENT_TYPE, APPLICATION_X_DMAP_TAGGED).header("Connection", "close");

        response.header(HttpHeaders.CONTENT_LENGTH, Long.toString(buffer.length));
        if (buffer.length == total) {
            response.status(Response.Status.OK);
        } else {
            response.status(PARTIAL_CONTENT);
            response.header("Content-Range", "bytes " + position + "-" + (position + buffer.length - 1) + "/" + total);
        }
        response.entity(buffer);
        return response.build();
    }

    public static Response buildBinaryResponse(byte[] buffer, String dmapKey, String dmapServiceName) {

        ResponseBuilder response = Response.ok()
                .header(HttpHeaders.DATE, DmapUtil.now())
                .header(dmapKey, dmapServiceName)
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_OCTET_STREAM)
                .header(HttpHeaders.CONTENT_ENCODING, "gzip");
        response.status(Response.Status.OK);
        response.entity(buffer);
        response.header(HttpHeaders.CONTENT_LENGTH, Long.toString(buffer.length));
        return response.build();
    }

    private static ResponseBuilder buildResponse(String dmapKey, String dmapServiceName) {
        return Response.ok()
                .header(HttpHeaders.DATE, DmapUtil.now())
                .header(dmapKey, dmapServiceName)
                .header(HttpHeaders.CONTENT_TYPE, APPLICATION_X_DMAP_TAGGED)
                .header("Connection", "Keep-Alive")
                .status(Response.Status.OK);
    }

    enum SecurityType {
        BASIC, DIGEST
    }

    public static Response buildAuthenticationResponse(String dmapKey, String dmapServiceName, SecurityType sm) throws NoSuchAlgorithmException, UnsupportedEncodingException {
        ResponseBuilder builder = Response.ok()
                .header(HttpHeaders.DATE, DmapUtil.now())
                .header(dmapKey, dmapServiceName)
                .header(HttpHeaders.CONTENT_TYPE, MediaType.TEXT_HTML)
                .header(HttpHeaders.CONTENT_LENGTH, "0")
                .header("Connection", "Keep-Alive")
                .status(Response.Status.UNAUTHORIZED);

        switch (sm) {
            case BASIC:
                builder.header(HttpHeaders.WWW_AUTHENTICATE, "Basic realm=\"" + DmapUtil.DAAP_REALM + "\"");
                break;
            case DIGEST:
                builder.header(HttpHeaders.WWW_AUTHENTICATE, "Digest realm=\"" + DmapUtil.DAAP_REALM + "\", nonce=\"" + DmapUtil.nonce() + "\"");
                break;
            default:
                throw new NotImplementedException();
        }
        return builder.build();

    }

    public static Response buildEmptyResponse(String dmapKey, String dmapServiceName) {
        return buildResponse(dmapKey, dmapServiceName).status(Response.Status.NO_CONTENT).build();
    }

    public static String toHex(String value) {
        return toHex(value.getBytes(StandardCharsets.UTF_8));
    }

    public static String toHex(byte[] code) {
        StringBuilder sb = new StringBuilder();
        for (byte b : code) {
            sb.append("%02x".formatted(b & 0xff));
        }
        return sb.toString().toUpperCase();
    }

    public static String toServiceGuid(String name) {
        return toHex((name + "1111111111111111").getBytes(StandardCharsets.UTF_8)).substring(0, 16);
    }

    /**
     * An id of a server, the same each time it runs. Servers must not have one in common, or a client may
     * take them for the same library.
     *
     * @param kind what the id is for
     * @param name the name of the server
     * @return positive
     */
    public static long toServerId(String kind, String name) {
        String host;
        try {
            host = InetAddress.getLocalHost().getHostName();
        } catch (UnknownHostException e) {
            host = "";
        }
        UUID uuid = UUID.nameUUIDFromBytes((kind + '\n' + host + '\n' + name).getBytes(StandardCharsets.UTF_8));
        return uuid.getMostSignificantBits() & Long.MAX_VALUE;
    }

    public static String fromHex(String hex) {
        StringBuilder str = new StringBuilder();
        for (int i = 0; i < hex.length(); i += 2) {
            str.append((char) Integer.parseInt(hex.substring(i, i + 2), 16));
        }
        return str.toString();
    }

    /**
     * Converts an array of bytes to a hexadecimal string
     *
     * @param bytes array of bytes
     * @return hexadecimal representation
     */
    public static String toHexString(byte[] bytes) {
        StringBuilder s = new StringBuilder();
        for (byte b : bytes) {
            String h = Integer.toHexString(0x100 | b);
            s.append(h.substring(h.length() - 2).toUpperCase());
        }
        return s.toString();
    }

    public static String toMacString(byte[] bytes) {
        String hex = toHexString(bytes);
        return hex.substring(0, 2) + ":" + hex.substring(2, 4) + ":" + hex.substring(4, 6) + ":" + hex.substring(6, 8) + ":" + hex.substring(8, 10) + ":" + hex.substring(10, 12);
    }

    /**
     * Returns a suitable hardware address.
     *
     * @return a MAC address
     */
    public static byte[] getHardwareAddress() {
        try {
            // Search network interfaces for an interface with a valid, non-blocked hardware address
            for (NetworkInterface iface : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (iface.isLoopback())
                    continue;
                if (iface.isPointToPoint())
                    continue;
                if (!iface.isUp())
                    continue;
                try {
                    byte[] ifaceMacAddress = iface.getHardwareAddress();
                    if ((ifaceMacAddress != null) && (ifaceMacAddress.length == 6) && !isBlockedHardwareAddress(ifaceMacAddress)) {
                        logger.log(Level.INFO, "Hardware address is {0} ({1})", toHexString(ifaceMacAddress), iface.getDisplayName());
                        return Arrays.copyOfRange(ifaceMacAddress, 0, 6);
                    }
                } catch (Throwable _) {
                }
            }
        } catch (Throwable _) {
        }

        // Fallback to the IP address padded to 6 bytes
        try {
            byte[] hostAddress = Arrays.copyOfRange(InetAddress.getLocalHost().getAddress(), 0, 6);
            logger.log(Level.INFO, "Hardware address is {0} (IP address)", toHexString(hostAddress));
            return hostAddress;
        } catch (Throwable _) {
        }

        // Fallback to a constant
        logger.log(Level.INFO, "Hardware address is 00DEADBEEF00 (last resort)");
        return new byte[] {(byte) 0x00, (byte) 0xDE, (byte) 0xAD, (byte) 0xBE, (byte) 0xEF, (byte) 0x00};
    }

    /**
     * Decides whether or nor a given MAC address is the address of some virtual interface, like e.g. VMware's host-only interface (server-side).
     *
     * @param addr a MAC address
     * @return true if the MAC address is unsuitable as the device's hardware address
     */
    public static boolean isBlockedHardwareAddress(byte[] addr) {
        if ((addr[0] & 0x02) != 0)
            // Locally administered
            return true;
        else if ((addr[0] == 0x00) && (addr[1] == 0x50) && (addr[2] == 0x56))
            // VMware
            return true;
        else if ((addr[0] == 0x00) && (addr[1] == 0x1C) && (addr[2] == 0x42))
            // Parallels
            return true;
        else if ((addr[0] == 0x00) && (addr[1] == 0x25) && (addr[2] == (byte) 0xAE))
            // Microsoft
            return true;
        else
            return false;
    }

    public static NSDictionary requestPList(String username, String password) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL("https://homesharing.itunes.apple.com" + "/WebObjects/MZHomeSharing.woa/wa/getShareIdentifiers").openConnection();
        connection.setAllowUserInteraction(false);
        connection.setDoInput(true);
        connection.setDoOutput(true);

        connection.setRequestProperty("Viewer-Only-Client", "1");
        connection.setRequestProperty("User-Agent", "Remote/2.0");
        connection.setRequestProperty("Accept-Encoding", "gzip");
        connection.setRequestProperty("Connection", "keep-alive");
        connection.setRequestProperty("Content-Type", "text/xml");
        connection.setReadTimeout(0);

        NSDictionary root = new NSDictionary();
        root.put("appleId", username);
        root.put("guid", "empty");
        root.put("password", password);
        String xml = root.toXMLPropertyList();
        connection.connect();

        OutputStream os = connection.getOutputStream();
        BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(os, StandardCharsets.UTF_8));
        writer.write(xml);
        writer.flush();
        writer.close();
        os.close();

        if (connection.getResponseCode() >= HttpURLConnection.HTTP_UNAUTHORIZED)
            throw new Exception("HTTP Error Response Code: " + connection.getResponseCode());

        // obtain the encoding returned by the server
        String encoding = connection.getContentEncoding();

        InputStream inputStream;

        // create the appropriate stream wrapper based on the encoding type
        if (encoding != null && encoding.equalsIgnoreCase("gzip")) {
            inputStream = new GZIPInputStream(connection.getInputStream());
        } else if (encoding != null && encoding.equalsIgnoreCase("deflate")) {
            inputStream = new InflaterInputStream(connection.getInputStream(), new Inflater(true));
        } else {
            inputStream = connection.getInputStream();
        }
        NSDictionary dictionary = (NSDictionary) PropertyListParser.parse(inputStream);
        NSString o1 = (NSString) dictionary.get("spid");
        NSNumber o2 = (NSNumber) dictionary.get("status");
        NSNumber o3 = (NSNumber) dictionary.get("dsid");
        NSString o4 = (NSString) dictionary.get("sgid");
        if (o1 == null && o3 == null && o4 == null && o2.intValue() == 5505)
            throw new Exception("bad password");
        return dictionary;
    }
}
