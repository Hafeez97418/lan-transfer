package com.lantransfer.lan_transfer.model;

/** STOMP payload for discovery changes. */
public record PeerEvent(String eventType, PeerNode peer) {
}
