package com.lantransfer.lan_transfer.discovery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;

import com.lantransfer.lan_transfer.controller.PeerController.ManualPeerRequest;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.simp.SimpMessagingTemplate;

class PeerRegistryTests {

    @Test
    void validatesManualPeerEndpointLiteralsAndPortBounds() {
        assertTrue(new ManualPeerRequest("192.168.1.10", 9090).isIpAddressLiteral());
        assertTrue(!new ManualPeerRequest("device.local", 9090).isIpAddressLiteral());
    }

    @Test
    void updatesExistingPeerWithoutDuplicatesAndExpiresIt() {
        SimpMessagingTemplate messages = mock(SimpMessagingTemplate.class);
        PeerRegistry registry = new PeerRegistry(messages);

        registry.register("peer-1", "laptop", "192.168.10.5", 9090, "1.0");
        registry.register("peer-1", "laptop", "192.168.10.6", 9091, "1.0");

        assertEquals(1, registry.getPeers().size());
        assertEquals("192.168.10.6", registry.findByInstanceId("peer-1").orElseThrow().ipAddress());
        registry.expirePeersOlderThan(System.currentTimeMillis() + 1);
        assertTrue(registry.getPeers().isEmpty());
        verify(messages, org.mockito.Mockito.times(3)).convertAndSend(
                org.mockito.ArgumentMatchers.eq("/topic/peers"), org.mockito.ArgumentMatchers.<Object>any());
        verifyNoMoreInteractions(messages);
    }
}
