package com.lantransfer.lan_transfer.discovery;

import tools.jackson.databind.ObjectMapper;
import com.lantransfer.lan_transfer.config.DiscoveryConfig;
import com.lantransfer.lan_transfer.model.BeaconMessage;
import com.lantransfer.lan_transfer.transfer.TcpFileServer;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class UDPBroadcaster {

    private static final Logger log = LoggerFactory.getLogger(UDPBroadcaster.class);

    private final ObjectMapper objectMapper;
    private final DiscoveryConfig config;
    private final TcpFileServer tcpFileServer;
    private final String instanceId = UUID.randomUUID().toString();

    public UDPBroadcaster(ObjectMapper objectMapper, DiscoveryConfig config, TcpFileServer tcpFileServer) {
        this.objectMapper = objectMapper;
        this.config = config;
        this.tcpFileServer = tcpFileServer;
    }

    public String getInstanceId() {
        return instanceId;
    }

    @Scheduled(fixedDelayString = "${lan.discovery.broadcast-interval:3000}")
    public void broadcastBeacon() {
        if (!config.getDiscovery().isEnabled()) {
            return;
        }
        try {
            if (tcpFileServer.getBoundPort() < 1) return;
            BeaconMessage beacon = new BeaconMessage(instanceId, localHostname(),
                    tcpFileServer.getBoundPort(), config.getProtocol().getVersion());
            byte[] payload = objectMapper.writeValueAsBytes(beacon);
            InetAddress address = InetAddress.getByName(config.getDiscovery().getBroadcastAddress());
            DatagramPacket packet = new DatagramPacket(payload, payload.length, address,
                    config.getDiscovery().getUdpPort());
            try (DatagramSocket socket = new DatagramSocket()) {
                socket.setBroadcast(true);
                socket.send(packet);
            }
        } catch (Exception exception) {
            // Broadcast may be unavailable on a firewall-restricted or changing network.
            log.debug("Could not broadcast LAN discovery beacon: {}", exception.getMessage());
        }
    }

    private String localHostname() {
        try {
            return InetAddress.getLocalHost().getHostName();
        } catch (Exception exception) {
            return "unknown-host";
        }
    }
}
