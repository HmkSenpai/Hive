package com.example.hive.protocol;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class FrameCodecTest {

    @Test
    void roundTripJsonPingPongAndFileChunk() throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Frame json = Frame.json("{\"v\":1,\"type\":\"PING\"}");
        Frame ping = Frame.ping();
        Frame pong = Frame.pong();
        byte[] chunkData = new byte[] {1, 2, 3, 4, 5, (byte) 0xFF};
        Frame chunk = Frame.fileChunk(17, 3, chunkData);

        FrameCodec.writeFrame(out, json);
        FrameCodec.writeFrame(out, ping);
        FrameCodec.writeFrame(out, pong);
        FrameCodec.writeFrame(out, chunk);

        ByteArrayInputStream in = new ByteArrayInputStream(out.toByteArray());

        Frame r1 = FrameCodec.readFrame(in);
        assertEquals(FrameType.JSON, r1.getType());
        assertEquals("{\"v\":1,\"type\":\"PING\"}", r1.getJsonText());

        Frame r2 = FrameCodec.readFrame(in);
        assertEquals(FrameType.PING, r2.getType());

        Frame r3 = FrameCodec.readFrame(in);
        assertEquals(FrameType.PONG, r3.getType());

        Frame r4 = FrameCodec.readFrame(in);
        assertEquals(FrameType.FILE_CHUNK, r4.getType());
        assertEquals(17, r4.getTransferId());
        assertEquals(3, r4.getChunkIndex());
        assertArrayEquals(chunkData, r4.getPayload());

        assertNull(FrameCodec.readFrame(in));
    }

    @Test
    void rejectsOversizedJsonAndUnknownFrameType() {
        String tooBig = "a".repeat(ProtocolConstants.MAX_JSON_FRAME_BYTES + 1);
        assertThrows(ProtocolException.class, () -> Frame.json(tooBig));

        byte[] badType = ByteBuffer.allocate(5).putInt(1).put((byte) 0x7F).array();
        assertThrows(ProtocolException.class, () -> FrameCodec.readFrame(new ByteArrayInputStream(badType)));

        byte[] zeroLen = ByteBuffer.allocate(4).putInt(0).array();
        assertThrows(ProtocolException.class, () -> FrameCodec.readFrame(new ByteArrayInputStream(zeroLen)));

        byte[] pingWithPayload = ByteBuffer.allocate(6)
                .putInt(2)
                .put(FrameType.PING.getCode())
                .put((byte) 0x00)
                .array();
        assertThrows(ProtocolException.class, () -> FrameCodec.readFrame(new ByteArrayInputStream(pingWithPayload)));

        byte[] utf8Json = "{\"msg\":\"école\"}".getBytes(StandardCharsets.UTF_8);
        byte[] valid = ByteBuffer.allocate(5 + utf8Json.length)
                .putInt(1 + utf8Json.length)
                .put(FrameType.JSON.getCode())
                .put(utf8Json)
                .array();
        Frame decoded = assertDoesNotThrowRead(valid);
        assertEquals("{\"msg\":\"école\"}", decoded.getJsonText());
    }

    private Frame assertDoesNotThrowRead(byte[] raw) {
        try {
            return FrameCodec.readFrame(new ByteArrayInputStream(raw));
        } catch (Exception e) {
            throw new AssertionError(e);
        }
    }
}
