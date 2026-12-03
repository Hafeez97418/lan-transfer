package com.lantransfer.lan_transfer.model;

/** Wire format sent in each UDP discovery datagram. */
public record BeaconMessage(String instanceId, String hostname, int tcpPort, String version) {
}
