package com.lantransfer.lan_transfer.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.validation.annotation.Validated;

/** Central configuration for LAN discovery and the future transfer endpoint. */
@Configuration
@Validated
@ConfigurationProperties(prefix = "lan")
public class DiscoveryConfig {

    private Discovery discovery = new Discovery();
    private Transfer transfer = new Transfer();
    private Protocol protocol = new Protocol();

    public Discovery getDiscovery() { return discovery; }
    public void setDiscovery(Discovery discovery) { this.discovery = discovery; }
    public Transfer getTransfer() { return transfer; }
    public void setTransfer(Transfer transfer) { this.transfer = transfer; }
    public Protocol getProtocol() { return protocol; }
    public void setProtocol(Protocol protocol) { this.protocol = protocol; }

    public static class Discovery {
        private boolean enabled = true;
        private int udpPort = 9876;
        private String broadcastAddress = "255.255.255.255";
        private long broadcastInterval = 3000;
        private long peerTimeout = 10000;
        private long cleanupInterval = 2000;
        public boolean isEnabled() { return enabled; }
        public void setEnabled(boolean enabled) { this.enabled = enabled; }
        public int getUdpPort() { return udpPort; }
        public void setUdpPort(int udpPort) { this.udpPort = udpPort; }
        public String getBroadcastAddress() { return broadcastAddress; }
        public void setBroadcastAddress(String broadcastAddress) { this.broadcastAddress = broadcastAddress; }
        public long getBroadcastInterval() { return broadcastInterval; }
        public void setBroadcastInterval(long broadcastInterval) { this.broadcastInterval = broadcastInterval; }
        public long getPeerTimeout() { return peerTimeout; }
        public void setPeerTimeout(long peerTimeout) { this.peerTimeout = peerTimeout; }
        public long getCleanupInterval() { return cleanupInterval; }
        public void setCleanupInterval(long cleanupInterval) { this.cleanupInterval = cleanupInterval; }
    }

    public static class Transfer {
        private int tcpPort = 9090;
        public int getTcpPort() { return tcpPort; }
        public void setTcpPort(int tcpPort) { this.tcpPort = tcpPort; }
    }

    public static class Protocol {
        private String version = "1.0";
        public String getVersion() { return version; }
        public void setVersion(String version) { this.version = version; }
    }
}
