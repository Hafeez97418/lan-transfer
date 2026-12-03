package com.lantransfer.lan_transfer.transfer;

import com.lantransfer.lan_transfer.config.DiscoveryConfig;
import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.stereotype.Component;

@Component
public class BinaryProtocolReader {
    private static final byte[] MAGIC = {'L', 'A', 'N', 'F'};
    private final DiscoveryConfig config;

    public BinaryProtocolReader(DiscoveryConfig config) { this.config = config; }

    public TransferHeader readHeader(DataInputStream input) throws IOException {
        try {
            byte[] magic = input.readNBytes(4);
            if (magic.length != 4 || !java.util.Arrays.equals(MAGIC, magic)) {
                throw new BinaryProtocolException("Invalid transfer magic bytes");
            }
            if (input.readUnsignedByte() != 1) {
                throw new BinaryProtocolException("Unsupported transfer protocol version");
            }
            int filenameLength = input.readInt();
            if (filenameLength < 1 || filenameLength > config.getTransfer().getMaxFilenameLength()) {
                throw new BinaryProtocolException("Invalid filename length");
            }
            byte[] filename = input.readNBytes(filenameLength);
            if (filename.length != filenameLength) {
                throw new EOFException("Truncated transfer filename");
            }
            long size = input.readLong();
            if (size < 0 || size > config.getTransfer().getMaxFileSize()) {
                throw new BinaryProtocolException("Invalid or oversized file length");
            }
            return new TransferHeader(new String(filename, StandardCharsets.UTF_8), size);
        } catch (EOFException exception) {
            throw new BinaryProtocolException("Truncated transfer header");
        }
    }
}
