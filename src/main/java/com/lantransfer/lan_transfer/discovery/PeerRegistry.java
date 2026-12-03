package com.lantransfer.lan_transfer.discovery;

import com.lantransfer.lan_transfer.model.PeerEvent;
import com.lantransfer.lan_transfer.model.PeerNode;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

@Component
public class PeerRegistry {

    private final ConcurrentMap<String, PeerNode> peers = new ConcurrentHashMap<>();
    private final Set<String> manualPeerIds = ConcurrentHashMap.newKeySet();
    private final SimpMessagingTemplate messagingTemplate;

    public PeerRegistry(SimpMessagingTemplate messagingTemplate) {
        this.messagingTemplate = messagingTemplate;
    }

    public PeerNode register(String instanceId, String hostname, String sourceIp, int tcpPort, String version) {
        PeerNode candidate = new PeerNode(instanceId, hostname, sourceIp, tcpPort, version,
                System.currentTimeMillis());
        Change change = new Change();
        PeerNode stored = peers.compute(instanceId, (id, previous) -> {
            if (previous == null) {
                change.eventType = "PEER_DISCOVERED";
                return candidate;
            }
            if (!sameEndpoint(previous, candidate)) {
                change.eventType = "PEER_UPDATED";
            }
            return candidate;
        });
        if (change.eventType != null) {
            publish(change.eventType, stored);
        }
        return stored;
    }

    public PeerNode registerManual(String ipAddress, int tcpPort, String version) {
        String id = "manual:" + ipAddress + ':' + tcpPort;
        manualPeerIds.add(id);
        return register(id, "manual-peer", ipAddress, tcpPort, version);
    }

    public Optional<PeerNode> findByInstanceId(String instanceId) {
        return Optional.ofNullable(peers.get(instanceId));
    }

    public List<PeerNode> getPeers() {
        return peers.values().stream()
                .sorted(Comparator.comparing(PeerNode::hostname).thenComparing(PeerNode::instanceId))
                .toList();
    }

    public boolean remove(String instanceId) {
        PeerNode removed = peers.remove(instanceId);
        manualPeerIds.remove(instanceId);
        if (removed != null) {
            publish("PEER_REMOVED", removed);
            return true;
        }
        return false;
    }

    public void expirePeersOlderThan(long cutoffTimestamp) {
        peers.forEach((id, peer) -> {
            if (!manualPeerIds.contains(id) && peer.lastSeenTimestamp() < cutoffTimestamp
                    && peers.remove(id, peer)) {
                publish("PEER_EXPIRED", peer);
            }
        });
    }

    private boolean sameEndpoint(PeerNode first, PeerNode second) {
        return first.hostname().equals(second.hostname())
                && first.ipAddress().equals(second.ipAddress())
                && first.tcpPort() == second.tcpPort()
                && first.version().equals(second.version());
    }

    private void publish(String eventType, PeerNode peer) {
        messagingTemplate.convertAndSend("/topic/peers", new PeerEvent(eventType, peer));
    }

    private static final class Change {
        private String eventType;
    }
}
