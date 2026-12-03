package com.lantransfer.lan_transfer.transfer;

import com.lantransfer.lan_transfer.config.DiscoveryConfig;
import com.lantransfer.lan_transfer.discovery.PeerRegistry;
import com.lantransfer.lan_transfer.model.PeerNode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.RejectedExecutionException;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

@Service
public class TransferService {
    private final PeerRegistry peers; private final TransferManager manager; private final FileSender sender; private final DiscoveryConfig config; private final ExecutorService executor;
    public TransferService(PeerRegistry peers, TransferManager manager, FileSender sender, DiscoveryConfig config, @Qualifier("transferExecutor") ExecutorService executor) { this.peers=peers; this.manager=manager; this.sender=sender; this.config=config; this.executor=executor; }
    public String queueSend(String peerId, String sourcePath) {
        PeerNode peer=peers.findByInstanceId(peerId).orElseThrow(() -> new IllegalArgumentException("Peer was not found"));
        Path source=Path.of(sourcePath).toAbsolutePath().normalize();
        try { if(!Files.isRegularFile(source)||!Files.isReadable(source)) throw new IllegalArgumentException("sourcePath must identify a readable regular file"); long size=Files.size(source); if(size>config.getTransfer().getMaxFileSize()) throw new IllegalArgumentException("Source file exceeds maximum size"); String id=manager.create(TransferDirection.SEND,source.getFileName().toString(),size); try { executor.submit(() -> sender.send(id,source,peer)); return id; } catch(RejectedExecutionException e) { manager.failed(id,"Transfer queue is full"); throw new IllegalStateException("Transfer queue is full"); } } catch(java.io.IOException e) { throw new IllegalArgumentException("Cannot read source file"); }
    }
    public TransferManager manager() { return manager; }
}
