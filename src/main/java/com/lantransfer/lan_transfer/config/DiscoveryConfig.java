package com.lantransfer.lan_transfer.config;

import jakarta.annotation.PostConstruct;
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

    @PostConstruct
    void validateTransferSettings() {
        if (transfer.tcpPort < 1 || transfer.tcpPort > 65535
                || transfer.fallbackPortStart < 1 || transfer.fallbackPortEnd > 65535
                || transfer.fallbackPortStart > transfer.fallbackPortEnd
                || transfer.bufferSize < 1024 || transfer.maxConcurrentTransfers < 5
                || transfer.queueCapacity < 1 || transfer.connectionTimeout < 1
                || transfer.socketReadTimeout < 1 || transfer.maxFileSize < 0
                || transfer.maxFilenameLength < 1 || transfer.downloadDirectory == null
                || transfer.downloadDirectory.isBlank() || transfer.progressUpdateInterval < 1) {
            throw new IllegalStateException("Invalid lan.transfer configuration");
        }
    }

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
        private int fallbackPortStart = 9091;
        private int fallbackPortEnd = 9099;
        private int bufferSize = 65536;
        private int maxConcurrentTransfers = 5;
        private int queueCapacity = 20;
        private int connectionTimeout = 5000;
        private int socketReadTimeout = 30000;
        private long maxFileSize = 1073741824L;
        private int maxFilenameLength = 255;
        private String downloadDirectory = "downloads";
        private long progressUpdateInterval = 500;
        public int getTcpPort() { return tcpPort; }
        public void setTcpPort(int tcpPort) { this.tcpPort = tcpPort; }
        public int getFallbackPortStart() { return fallbackPortStart; }
        public void setFallbackPortStart(int fallbackPortStart) { this.fallbackPortStart = fallbackPortStart; }
        public int getFallbackPortEnd() { return fallbackPortEnd; }
        public void setFallbackPortEnd(int fallbackPortEnd) { this.fallbackPortEnd = fallbackPortEnd; }
        public int getBufferSize() { return bufferSize; }
        public void setBufferSize(int bufferSize) { this.bufferSize = bufferSize; }
        public int getMaxConcurrentTransfers() { return maxConcurrentTransfers; }
        public void setMaxConcurrentTransfers(int maxConcurrentTransfers) { this.maxConcurrentTransfers = maxConcurrentTransfers; }
        public int getQueueCapacity() { return queueCapacity; }
        public void setQueueCapacity(int queueCapacity) { this.queueCapacity = queueCapacity; }
        public int getConnectionTimeout() { return connectionTimeout; }
        public void setConnectionTimeout(int connectionTimeout) { this.connectionTimeout = connectionTimeout; }
        public int getSocketReadTimeout() { return socketReadTimeout; }
        public void setSocketReadTimeout(int socketReadTimeout) { this.socketReadTimeout = socketReadTimeout; }
        public long getMaxFileSize() { return maxFileSize; }
        public void setMaxFileSize(long maxFileSize) { this.maxFileSize = maxFileSize; }
        public int getMaxFilenameLength() { return maxFilenameLength; }
        public void setMaxFilenameLength(int maxFilenameLength) { this.maxFilenameLength = maxFilenameLength; }
        public String getDownloadDirectory() { return downloadDirectory; }
        public void setDownloadDirectory(String downloadDirectory) { this.downloadDirectory = downloadDirectory; }
        public long getProgressUpdateInterval() { return progressUpdateInterval; }
        public void setProgressUpdateInterval(long progressUpdateInterval) { this.progressUpdateInterval = progressUpdateInterval; }
    }

    public static class Protocol {
        private String version = "1.0";
        public String getVersion() { return version; }
        public void setVersion(String version) { this.version = version; }
    }
}
