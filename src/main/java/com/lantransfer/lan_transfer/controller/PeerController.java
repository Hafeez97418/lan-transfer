package com.lantransfer.lan_transfer.controller;

import com.lantransfer.lan_transfer.discovery.PeerDiscoveryService;
import com.lantransfer.lan_transfer.discovery.PeerRegistry;
import com.lantransfer.lan_transfer.model.PeerNode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import java.net.InetAddress;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/peers")
public class PeerController {

    private final PeerRegistry peerRegistry;
    private final PeerDiscoveryService peerDiscoveryService;

    public PeerController(PeerRegistry peerRegistry, PeerDiscoveryService peerDiscoveryService) {
        this.peerRegistry = peerRegistry;
        this.peerDiscoveryService = peerDiscoveryService;
    }

    @GetMapping
    public List<PeerNode> peers() {
        return peerRegistry.getPeers();
    }

    @PostMapping("/connect")
    public ResponseEntity<ManualPeerResponse> connect(@Valid @RequestBody ManualPeerRequest request) {
        PeerNode peer = peerDiscoveryService.registerManualPeer(request.ipAddress(), request.tcpPort());
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(new ManualPeerResponse(
                "REGISTERED", "Peer endpoint was registered; no TCP connection was attempted.", peer));
    }

    public record ManualPeerRequest(
            @NotBlank String ipAddress,
            @Min(1) @Max(65535) int tcpPort) {
        @AssertTrue(message = "ipAddress must be a valid IPv4 or IPv6 literal")
        public boolean isIpAddressLiteral() {
            if (ipAddress == null || ipAddress.isBlank() || (!ipAddress.contains(".") && !ipAddress.contains(":"))) {
                return false;
            }
            try {
                if (ipAddress.contains(":")) {
                    if (!ipAddress.matches("[0-9A-Fa-f:.%]+")) {
                        return false;
                    }
                } else if (!ipAddress.matches("(?:[0-9]{1,3}\\.){3}[0-9]{1,3}")) {
                    return false;
                }
                InetAddress.getByName(ipAddress);
                return true;
            } catch (Exception exception) {
                return false;
            }
        }
    }

    public record ManualPeerResponse(String status, String message, PeerNode peer) {
    }
}
