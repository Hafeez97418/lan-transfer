package com.lantransfer.lan_transfer.transfer;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.lantransfer.lan_transfer.config.DiscoveryConfig;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.mockito.Mockito;

class FileReceiverTests {
    @TempDir Path directory;

    @Test
    void streamsPayloadAndAvoidsFilenameCollision() throws Exception {
        DiscoveryConfig config = config();
        TransferManager manager = new TransferManager(Mockito.mock(SimpMessagingTemplate.class), config);
        FileReceiver receiver = new FileReceiver(new BinaryProtocolReader(config), config, manager);
        byte[] payload = "hello LAN".getBytes();
        Files.writeString(directory.resolve("note.txt"), "old");
        ByteArrayOutputStream frame = new ByteArrayOutputStream();
        new BinaryProtocolWriter().writeHeader(new DataOutputStream(frame), new TransferHeader("note.txt", payload.length));
        frame.write(payload);

        TransferResult result = receiver.receive(new DataInputStream(new ByteArrayInputStream(frame.toByteArray())));
        assertEquals(TransferStatus.COMPLETED, result.status());
        assertEquals("note (1).txt", result.filename());
        assertArrayEquals(payload, Files.readAllBytes(directory.resolve("note (1).txt")));
    }

    @Test
    void rejectsTraversalBeforeCreatingDestination() throws Exception {
        DiscoveryConfig config = config();
        FileReceiver receiver = new FileReceiver(new BinaryProtocolReader(config), config,
                new TransferManager(Mockito.mock(SimpMessagingTemplate.class), config));
        ByteArrayOutputStream frame = new ByteArrayOutputStream();
        new BinaryProtocolWriter().writeHeader(new DataOutputStream(frame), new TransferHeader("../bad.txt", 0));
        assertThrows(BinaryProtocolException.class,
                () -> receiver.receive(new DataInputStream(new ByteArrayInputStream(frame.toByteArray()))));
    }

    private DiscoveryConfig config() { DiscoveryConfig config = new DiscoveryConfig(); config.getTransfer().setDownloadDirectory(directory.toString()); return config; }
}
