package com.lantransfer.lan_transfer.discovery;

import tools.jackson.databind.ObjectMapper;
import com.lantransfer.lan_transfer.config.DiscoveryConfig;
import com.lantransfer.lan_transfer.model.BeaconMessage;
import jakarta.annotation.PreDestroy;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetSocketAddress;
import java.net.SocketException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

@Component
public class UDPListener {

    private static final Logger log = LoggerFactory.getLogger(UDPListener.class);
    private static final int MAX_PACKET_SIZE = 8192;

    private final ObjectMapper objectMapper;
    private final DiscoveryConfig config;
    private final UDPBroadcaster broadcaster;
    private final PeerRegistry peerRegistry;
    private final ExecutorService discoveryExecutor;
    private final AtomicBoolean running = new AtomicBoolean();
    private volatile DatagramSocket socket;

    public UDPListener(ObjectMapper objectMapper, DiscoveryConfig config, UDPBroadcaster broadcaster,
            PeerRegistry peerRegistry, @Qualifier("discoveryExecutor") ExecutorService discoveryExecutor) {
        this.objectMapper = objectMapper;
        this.config = config;
        this.broadcaster = broadcaster;
        this.peerRegistry = peerRegistry;
        this.discoveryExecutor = discoveryExecutor;
    }

    public void start() {
        if (config.getDiscovery().isEnabled() && running.compareAndSet(false, true)) {
            discoveryExecutor.submit(this::listen);
        }
    }

    private void listen() {
        try (DatagramSocket listener = new DatagramSocket(null)) {
            listener.setReuseAddress(true);
            listener.bind(new InetSocketAddress(config.getDiscovery().getUdpPort()));
            socket = listener;
            log.info("Listening for LAN discovery beacons on UDP port {}", config.getDiscovery().getUdpPort());
            while (running.get() && !listener.isClosed()) {
                DatagramPacket packet = new DatagramPacket(new byte[MAX_PACKET_SIZE], MAX_PACKET_SIZE);
                try {
                    listener.receive(packet);
                    process(packet);
                } catch (SocketException exception) {
                    if (running.get()) {
                        log.warn("LAN discovery listener socket failed: {}", exception.getMessage());
                    }
                    break;
                } catch (Exception exception) {
                    // A malformed packet must never stop reception of later valid packets.
                    log.debug("Ignoring invalid LAN discovery packet: {}", exception.getMessage());
                }
            }
        } catch (Exception exception) {
            if (running.get()) {
                log.warn("Could not start LAN discovery listener: {}", exception.getMessage());
            }
        } finally {
            socket = null;
            running.set(false);
        }
    }

    void process(DatagramPacket packet) {
        try {
            String json = new String(packet.getData(), packet.getOffset(), packet.getLength(), StandardCharsets.UTF_8);
            BeaconMessage beacon = objectMapper.readValue(json, BeaconMessage.class);
            if (!isValid(beacon) || broadcaster.getInstanceId().equals(beacon.instanceId())) {
                return;
            }
            peerRegistry.register(beacon.instanceId(), beacon.hostname(),
                    packet.getAddress().getHostAddress(), beacon.tcpPort(), beacon.version());
        } catch (Exception exception) {
            log.debug("Ignoring malformed LAN discovery beacon: {}", exception.getMessage());
        }
    }

    private boolean isValid(BeaconMessage beacon) {
        return beacon != null
                && hasText(beacon.instanceId())
                && hasText(beacon.hostname())
                && hasText(beacon.version())
                && beacon.tcpPort() >= 1 && beacon.tcpPort() <= 65535
                && config.getProtocol().getVersion().equals(beacon.version());
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    @PreDestroy
    public void stop() {
        running.set(false);
        DatagramSocket currentSocket = socket;
        if (currentSocket != null) {
            currentSocket.close();
        }
    }
}
