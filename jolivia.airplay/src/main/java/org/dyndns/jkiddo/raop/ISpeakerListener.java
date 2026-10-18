package org.dyndns.jkiddo.raop;

import org.dyndns.jkiddo.raop.client.model.DeviceConnection;


public interface ISpeakerListener {

    String RAOP_TYPE = "_raop._tcp.local.";

    void removeAvailableSpeaker(String server, int port);

    void registerAvailableSpeaker(DeviceConnection device);

}
