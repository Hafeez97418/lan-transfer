package com.lantransfer.lan_transfer.model;

/** A device endpoint learned from a discovery beacon or manual registration. */
public record PeerNode(
        String instanceId,
        String hostname,
        String ipAddress,
        int tcpPort,
        String version,
        long lastSeenTimestamp) {
}
