package com.lantransfer.lan_transfer.transfer;

import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.stereotype.Component;

@Component
public class BinaryProtocolWriter {
    private static final byte[] MAGIC = {'L', 'A', 'N', 'F'};
    private static final byte VERSION = 1;

    public void writeHeader(DataOutputStream output, TransferHeader header) throws IOException {
        byte[] filename = header.filename().getBytes(StandardCharsets.UTF_8);
        output.write(MAGIC);
        output.writeByte(VERSION);
        output.writeInt(filename.length);
        output.write(filename);
        output.writeLong(header.fileSize());
    }
}
