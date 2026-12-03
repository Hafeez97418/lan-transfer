package com.lantransfer.lan_transfer.discovery;

import com.lantransfer.lan_transfer.config.DiscoveryConfig;
import com.lantransfer.lan_transfer.model.PeerNode;
import jakarta.annotation.PostConstruct;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/** Coordinates the non-blocking listener lifecycle and periodic registry cleanup. */
@Service
public class PeerDiscoveryService {

    private final UDPListener listener;
    private final PeerRegistry peerRegistry;
    private final DiscoveryConfig config;

    public PeerDiscoveryService(UDPListener listener, PeerRegistry peerRegistry, DiscoveryConfig config) {
        this.listener = listener;
        this.peerRegistry = peerRegistry;
        this.config = config;
    }

    @PostConstruct
    public void start() {
        listener.start();
    }

    @Scheduled(fixedDelayString = "${lan.discovery.cleanup-interval:2000}")
    public void expireStalePeers() {
        if (config.getDiscovery().isEnabled()) {
            peerRegistry.expirePeersOlderThan(System.currentTimeMillis() - config.getDiscovery().getPeerTimeout());
        }
    }

    public PeerNode registerManualPeer(String ipAddress, int tcpPort) {
        return peerRegistry.registerManual(ipAddress, tcpPort, config.getProtocol().getVersion());
    }
}
