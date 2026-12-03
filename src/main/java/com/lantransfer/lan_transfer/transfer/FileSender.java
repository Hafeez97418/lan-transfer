package com.lantransfer.lan_transfer.transfer;

import com.lantransfer.lan_transfer.config.DiscoveryConfig;
import com.lantransfer.lan_transfer.model.PeerNode;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataOutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import org.springframework.stereotype.Component;

@Component
public class FileSender {
    private final BinaryProtocolWriter writer; private final DiscoveryConfig config; private final TransferManager manager;
    public FileSender(BinaryProtocolWriter writer, DiscoveryConfig config, TransferManager manager) { this.writer=writer; this.config=config; this.manager=manager; }
    public void send(String id, Path source, PeerNode peer) {
        send(id, source, peer, source.getFileName().toString());
    }
    public void send(String id, Path source, PeerNode peer, String transferFilename) {
        try {
            if (!Files.isRegularFile(source) || !Files.isReadable(source)) throw new IllegalArgumentException("Source file is not a readable regular file");
            long size=Files.size(source); if(size>config.getTransfer().getMaxFileSize()) throw new IllegalArgumentException("Source file exceeds maximum size");
            manager.started(id);
            try (Socket socket=new Socket()) {
                socket.connect(new InetSocketAddress(peer.ipAddress(), peer.tcpPort()), config.getTransfer().getConnectionTimeout()); socket.setSoTimeout(config.getTransfer().getSocketReadTimeout());
                try (DataOutputStream output=new DataOutputStream(new BufferedOutputStream(socket.getOutputStream())); BufferedInputStream input=new BufferedInputStream(Files.newInputStream(source))) {
                    writer.writeHeader(output,new TransferHeader(transferFilename,size)); MessageDigest digest=MessageDigest.getInstance("SHA-256"); byte[] buffer=new byte[config.getTransfer().getBufferSize()]; long copied=0; int read;
                    while((read=input.read(buffer))!=-1) { if(manager.isCancelled(id)) throw new java.util.concurrent.CancellationException("Transfer cancelled"); output.write(buffer,0,read); digest.update(buffer,0,read); copied+=read; manager.progress(id,copied); }
                    output.flush(); manager.completed(id,hex(digest.digest()));
                }
            }
        } catch (Exception e) { manager.failed(id, e.getMessage()); }
    }
    private String hex(byte[] bytes) { StringBuilder value=new StringBuilder(); for(byte b:bytes) value.append(String.format("%02x",b)); return value.toString(); }
}
