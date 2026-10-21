/*
 * Copyright (c) 2011 Carson McDonald Permission is hereby granted, free of charge,
 * to any person obtaining a copy of this software and associated documentation files (the "Software"),
 * to deal in the Software without restriction, including without limitation the rights to use, copy,
 * modify, merge, publish, distribute, sublicense, and/or sell copies of the Software, and to permit
 * persons to whom the Software is furnished to do so, subject to the following conditions: The above
 * copyright notice and this permission notice shall be included in all copies or substantial portions
 * of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED, INCLUDING BUT
 * NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT.
 * IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN CONNECTION WITH THE SOFTWARE
 * OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */

package org.dyndns.jkiddo.raop.client;

import java.io.IOException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

import com.google.gson.Gson;
import org.dyndns.jkiddo.raop.client.command.PlayCommand;
import org.dyndns.jkiddo.raop.client.command.RateCommand;
import org.dyndns.jkiddo.raop.client.command.ScrubCommand;
import org.dyndns.jkiddo.raop.client.command.StopCommand;
import org.dyndns.jkiddo.raop.client.model.Device;
import org.dyndns.jkiddo.raop.client.model.DeviceConnection;
import org.dyndns.jkiddo.raop.client.model.DeviceResponse;
import org.eclipse.jetty.http.HttpHeader;
import org.eclipse.jetty.http.HttpStatus;
import org.eclipse.jetty.io.Content;
import org.eclipse.jetty.server.Handler;
import org.eclipse.jetty.server.Request;
import org.eclipse.jetty.server.Response;
import org.eclipse.jetty.util.Callback;
import org.eclipse.jetty.util.Fields;


public class JettyCommandService extends Handler.Abstract {

    private static final Logger LOGGER = Logger.getLogger(JettyCommandService.class.getName());

    private static final Map<String, Device> deviceMap = new HashMap<>();

    public static void addDevice(Device device) {
        if (!deviceMap.containsKey(device.getId())) {
            deviceMap.put(device.getId(), device);
        }
    }

    public static void removeDevice(String deviceId) {
        if (deviceMap.containsKey(deviceId)) {
            Device removedDevice = deviceMap.remove(deviceId);
            DeviceConnection deviceConnection = DeviceConnectionService.getConnection(removedDevice);
            if (deviceConnection != null) {
                deviceConnection.close();
            }
        }
    }

    private static void sendJson(int statusCode, Map<String, Object> responseMap, Response response, Callback callback) {
        response.setStatus(statusCode);
        Content.Sink.write(response, true, new Gson().toJson(responseMap) + System.lineSeparator(), callback);
    }

    private static void sendOKResponse(Response response, Callback callback) {
        Map<String, Object> responseMap = new HashMap<>();
        responseMap.put("responseCode", "OK");
        sendJson(HttpStatus.OK_200, responseMap, response, callback);
    }

    private static void sendErrorResponse(int statusCode, String errorMessage, Response response, Callback callback) {
        Map<String, Object> responseMap = new HashMap<>();
        responseMap.put("responseCode", "ERROR");
        responseMap.put("errorMessage", errorMessage);
        sendJson(statusCode, responseMap, response, callback);
    }

    @Override
    public boolean handle(Request request, Response response, Callback callback) throws Exception {
        if (!"/ci".equals(Request.getPathInContext(request)))
            return false;

        try {
            handleCommandRequest(Request.extractQueryParameters(request), response, callback);
        } catch (RuntimeException | IOException e) {
            LOGGER.log(Level.SEVERE, e.getMessage(), e);
            sendErrorResponse(HttpStatus.INTERNAL_SERVER_ERROR_500, e.getMessage(), response, callback);
        }
        return true;
    }

    private void handleCommandRequest(Fields request, Response response, Callback callback) throws IOException {
        response.getHeaders().put(HttpHeader.CONTENT_TYPE, "application/json;charset=utf-8");

        switch (Integer.parseInt(request.getValue("t"))) {
            case 1: // List devices
            {

                List<Map<String, Object>> deviceList = new ArrayList<>();
                for (Device device : deviceMap.values()) {
                    Map<String, Object> responseMap = new HashMap<>();
                    responseMap.put("deviceId", device.getId());
                    responseMap.put("deviceName", device.getName());
                    deviceList.add(responseMap);
                }

                Map<String, Object> responseMap = new HashMap<>();
                responseMap.put("responseCode", "OK");
                responseMap.put("devices", deviceList);
                sendJson(HttpStatus.OK_200, responseMap, response, callback);
            }
            break;
            case 2: // Start stream
            {
                String deviceId = request.getValue("d");
                String streamURL = request.getValue("s");

                Device device = deviceMap.get(deviceId);
                if (device == null) {
                    LOGGER.log(Level.SEVERE, "Device ID is not valid: " + deviceId);
                    sendErrorResponse(HttpStatus.INTERNAL_SERVER_ERROR_500, "Device ID is not valid: " + deviceId, response, callback);
                } else {
                    DeviceConnection deviceConnection = DeviceConnectionService.getConnection(device);

                    DeviceResponse deviceResponse = deviceConnection.sendCommand(new PlayCommand(URLDecoder.decode(streamURL, StandardCharsets.UTF_8), 0.0));

                    if (deviceResponse.getResponseCode() == 200) {
                        sendOKResponse(response, callback);
                    } else {
                        sendErrorResponse(HttpStatus.INTERNAL_SERVER_ERROR_500, deviceResponse.getResponseMessage(), response, callback);
                    }
                }
            }
            break;
            case 3: // Stop stream
            {
                String deviceId = request.getValue("d");

                Device device = deviceMap.get(deviceId);
                DeviceConnection deviceConnection = DeviceConnectionService.getConnection(device);

                DeviceResponse deviceResponse = deviceConnection.sendCommand(new StopCommand());

                if (deviceResponse.getResponseCode() == 200) {
                    sendOKResponse(response, callback);
                } else {
                    sendErrorResponse(HttpStatus.INTERNAL_SERVER_ERROR_500, deviceResponse.getResponseMessage(), response, callback);
                }
            }
            break;
            case 4: // Get current content play state
            {
                String deviceId = request.getValue("d");

                Device device = deviceMap.get(deviceId);
                DeviceConnection deviceConnection = DeviceConnectionService.getConnection(device);

                DeviceResponse deviceResponse = deviceConnection.sendCommand(new ScrubCommand());

                if (deviceResponse.getResponseCode() == 200) {
                    Map<String, Object> responseMap = new HashMap<>();
                    responseMap.put("responseCode", "OK");
                    responseMap.put("duration", deviceResponse.getContentParameterMap().get("duration"));
                    responseMap.put("position", deviceResponse.getContentParameterMap().get("position"));
                    sendJson(HttpStatus.OK_200, responseMap, response, callback);
                } else {
                    LOGGER.log(Level.INFO, "Error response: code=" + deviceResponse.getResponseCode() + " message=" + deviceResponse.getResponseMessage());
                    sendErrorResponse(HttpStatus.INTERNAL_SERVER_ERROR_500, deviceResponse.getResponseMessage(), response, callback);
                }
            }
            break;
            case 5: // Change the rate of playback
            {
                String deviceId = request.getValue("d");
                double rate = 0.0;
                boolean rateParsed = false;
                try {
                    rate = Double.parseDouble(request.getValue("r"));
                    rateParsed = true;
                } catch (NumberFormatException e) {
                    LOGGER.log(Level.INFO, "Could not parse rate parameter: " + request.getValue("r"));
                    sendErrorResponse(HttpStatus.INTERNAL_SERVER_ERROR_500, "Rate is not valid.", response, callback);
                }

                if (rateParsed) {
                    Device device = deviceMap.get(deviceId);
                    DeviceConnection deviceConnection = DeviceConnectionService.getConnection(device);

                    DeviceResponse deviceResponse = deviceConnection.sendCommand(new RateCommand(rate));

                    if (deviceResponse.getResponseCode() == 200) {
                        sendOKResponse(response, callback);
                    } else {
                        sendErrorResponse(HttpStatus.INTERNAL_SERVER_ERROR_500, deviceResponse.getResponseMessage(), response, callback);
                    }
                }
            }
            break;
            case 6: // Scrub to the given location in the stream
            {
                String deviceId = request.getValue("d");

                boolean scrubToParsed = false;
                double scrubTo = 0.0;
                try {
                    scrubTo = Double.parseDouble(request.getValue("p"));
                    scrubToParsed = true;
                } catch (NumberFormatException e) {
                    LOGGER.log(Level.INFO, "Could not parse position parameter: " + request.getValue("p"));
                    sendErrorResponse(HttpStatus.INTERNAL_SERVER_ERROR_500, "Position is not valid.", response, callback);
                }

                if (scrubToParsed) {
                    Device device = deviceMap.get(deviceId);
                    DeviceConnection deviceConnection = DeviceConnectionService.getConnection(device);

                    DeviceResponse deviceResponse = deviceConnection.sendCommand(new ScrubCommand(scrubTo));

                    if (deviceResponse.getResponseCode() == 200) {
                        Map<String, Object> responseMap = new HashMap<>();
                        responseMap.put("responseCode", "OK");
                        responseMap.put("duration", deviceResponse.getContentParameterMap().get("duration"));
                        responseMap.put("position", deviceResponse.getContentParameterMap().get("position"));
                        sendJson(HttpStatus.OK_200, responseMap, response, callback);
                    } else {
                        LOGGER.log(Level.INFO, "Error response: code=" + deviceResponse.getResponseCode() + " message=" + deviceResponse.getResponseMessage());
                        sendErrorResponse(HttpStatus.INTERNAL_SERVER_ERROR_500, deviceResponse.getResponseMessage(), response, callback);
                    }
                }
            }
            break;
            default: {
                LOGGER.log(Level.INFO, "Command not understood: " + request.getValue("t"));
                sendErrorResponse(HttpStatus.NOT_ACCEPTABLE_406, "Command not understood.", response, callback);
            }
        }
    }
}
