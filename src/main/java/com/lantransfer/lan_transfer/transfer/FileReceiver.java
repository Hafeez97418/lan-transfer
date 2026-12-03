package com.lantransfer.lan_transfer.transfer;

import com.lantransfer.lan_transfer.config.DiscoveryConfig;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import org.springframework.stereotype.Component;

@Component
public class FileReceiver {
    private final BinaryProtocolReader reader; private final DiscoveryConfig config; private final TransferManager manager;
    public FileReceiver(BinaryProtocolReader reader, DiscoveryConfig config, TransferManager manager) { this.reader=reader; this.config=config; this.manager=manager; }
    public TransferResult receive(DataInputStream input) throws IOException {
        TransferHeader header = reader.readHeader(input); String name = safeFilename(header.filename());
        Path dir = Path.of(config.getTransfer().getDownloadDirectory()).toAbsolutePath().normalize(); Files.createDirectories(dir);
        Path destination = uniquePath(dir, name); Path partial = destination.resolveSibling(destination.getFileName() + ".part");
        String id = manager.create(TransferDirection.RECEIVE, destination.getFileName().toString(), header.fileSize()); manager.started(id);
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256"); long copied = 0; byte[] buffer = new byte[config.getTransfer().getBufferSize()];
            try (BufferedOutputStream output = new BufferedOutputStream(Files.newOutputStream(partial))) {
                while (copied < header.fileSize()) { if (manager.isCancelled(id)) throw new java.util.concurrent.CancellationException("Transfer cancelled"); int read=input.read(buffer, 0, (int)Math.min(buffer.length, header.fileSize()-copied)); if (read < 0) throw new IOException("Peer disconnected before payload completed"); output.write(buffer,0,read); digest.update(buffer,0,read); copied += read; manager.progress(id,copied); }
            }
            Files.move(partial, destination); manager.completed(id, hex(digest.digest())); return manager.find(id).orElseThrow();
        } catch (Exception e) { Files.deleteIfExists(partial); manager.failed(id, e.getMessage()); if (e instanceof IOException io) throw io; throw new IOException("Receive failed", e); }
    }
    private String safeFilename(String filename) throws BinaryProtocolException { try { Path path=Path.of(filename); if (filename.isBlank() || path.isAbsolute() || path.getNameCount()!=1 || filename.contains("\\") || filename.contains("..")) throw new BinaryProtocolException("Unsafe filename"); return path.getFileName().toString(); } catch (java.nio.file.InvalidPathException e) { throw new BinaryProtocolException("Unsafe filename"); } }
    private Path uniquePath(Path directory, String name) { Path candidate=directory.resolve(name).normalize(); int n=1; int dot=name.lastIndexOf('.'); String stem=dot>0?name.substring(0,dot):name; String suffix=dot>0?name.substring(dot):""; while(Files.exists(candidate)) candidate=directory.resolve(stem+" ("+(n++)+")"+suffix); return candidate; }
    private String hex(byte[] bytes) { StringBuilder value=new StringBuilder(); for(byte b:bytes) value.append(String.format("%02x",b)); return value.toString(); }
}
