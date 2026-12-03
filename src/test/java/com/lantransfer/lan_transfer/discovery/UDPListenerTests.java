package com.lantransfer.lan_transfer.discovery;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;

import com.lantransfer.lan_transfer.config.DiscoveryConfig;
import java.net.DatagramPacket;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class UDPListenerTests {

    private final java.util.concurrent.ExecutorService executor = Executors.newSingleThreadExecutor();

    @AfterEach
    void shutDownExecutor() {
        executor.shutdownNow();
    }

    @Test
    void registersSourceAddressAndSuppressesSelfAndInvalidBeacons() throws Exception {
        DiscoveryConfig config = new DiscoveryConfig();
        UDPBroadcaster broadcaster = mock(UDPBroadcaster.class);
        PeerRegistry registry = mock(PeerRegistry.class);
        org.mockito.Mockito.when(broadcaster.getInstanceId()).thenReturn("self");
        UDPListener listener = new UDPListener(JsonMapper.builder().build(), config, broadcaster, registry, executor);
        byte[] valid = "{\"instanceId\":\"other\",\"hostname\":\"remote\",\"tcpPort\":9090,\"version\":\"1.0\"}"
                .getBytes(StandardCharsets.UTF_8);
        DatagramPacket packet = new DatagramPacket(valid, valid.length, InetAddress.getByName("192.0.2.20"), 9876);

        listener.process(packet);
        verify(registry).register("other", "remote", "192.0.2.20", 9090, "1.0");

        org.mockito.Mockito.when(broadcaster.getInstanceId()).thenReturn("other");
        listener.process(packet);
        listener.process(new DatagramPacket("not json".getBytes(StandardCharsets.UTF_8), 8,
                InetAddress.getByName("192.0.2.20"), 9876));
        verifyNoMoreInteractions(registry);
    }
}
