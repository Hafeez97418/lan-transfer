package com.lantransfer.lan_transfer.transfer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.lantransfer.lan_transfer.config.DiscoveryConfig;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import org.junit.jupiter.api.Test;

class BinaryProtocolTests {
    private final BinaryProtocolWriter writer = new BinaryProtocolWriter();
    private final BinaryProtocolReader reader = new BinaryProtocolReader(new DiscoveryConfig());

    @Test
    void roundTripsUtf8HeaderAndBigEndianSize() throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        writer.writeHeader(new DataOutputStream(bytes), new TransferHeader("résumé.txt", 987_654L));
        assertEquals(new TransferHeader("résumé.txt", 987_654L),
                reader.readHeader(new DataInputStream(new ByteArrayInputStream(bytes.toByteArray()))));
    }

    @Test
    void rejectsBadMagicVersionLengthAndNegativeSize() throws Exception {
        assertThrows(BinaryProtocolException.class, () -> reader.readHeader(input(new byte[] {'B','A','D','!'})));
        assertThrows(BinaryProtocolException.class, () -> reader.readHeader(input(new byte[] {'L','A','N','F',2})));
        ByteArrayOutputStream invalidLength = new ByteArrayOutputStream();
        DataOutputStream lengthOut = new DataOutputStream(invalidLength); lengthOut.writeBytes("LANF"); lengthOut.writeByte(1); lengthOut.writeInt(-1);
        assertThrows(BinaryProtocolException.class, () -> reader.readHeader(input(invalidLength.toByteArray())));
        ByteArrayOutputStream negativeSize = new ByteArrayOutputStream();
        DataOutputStream sizeOut = new DataOutputStream(negativeSize); sizeOut.writeBytes("LANF"); sizeOut.writeByte(1); sizeOut.writeInt(1); sizeOut.writeByte('a'); sizeOut.writeLong(-1);
        assertThrows(BinaryProtocolException.class, () -> reader.readHeader(input(negativeSize.toByteArray())));
    }

    private DataInputStream input(byte[] value) { return new DataInputStream(new ByteArrayInputStream(value)); }
}
