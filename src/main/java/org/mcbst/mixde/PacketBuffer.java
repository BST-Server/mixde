package org.mcbst.mixde;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

public final class PacketBuffer implements AutoCloseable {
    private final byte[] raw;
    private final DataInputStream in;
    private final ByteArrayOutputStream out;
    private final DataOutputStream data;

    private PacketBuffer(byte[] raw) {
        this.raw = raw;
        this.in = new DataInputStream(new ByteArrayInputStream(raw));
        this.out = null;
        this.data = null;
    }

    private PacketBuffer(int packetId) {
        this.raw = null;
        this.in = null;
        this.out = new ByteArrayOutputStream();
        this.data = new DataOutputStream(out);
        writeByte(packetId);
    }

    public static PacketBuffer read(byte[] raw) {
        return new PacketBuffer(raw);
    }

    public static PacketBuffer write(int packetId) {
        return new PacketBuffer(packetId);
    }

    public int readUnsignedByte() throws IOException {
        return in.readUnsignedByte();
    }

    public boolean readBoolean() throws IOException {
        return in.readBoolean();
    }

    public int readInt() throws IOException {
        return in.readInt();
    }

    public long readLong() throws IOException {
        return in.readLong();
    }

    public float readFloat() throws IOException {
        return in.readFloat();
    }

    public String readString(int maxLength) throws IOException {
        int len = in.readUnsignedShort();
        if (len > maxLength * 4) {
            throw new IOException("String too long: " + len);
        }
        byte[] data = new byte[len];
        in.readFully(data);
        return new String(data, StandardCharsets.UTF_8);
    }

    public Vector3f readVec3() throws IOException {
        return new Vector3f(readFloat(), readFloat(), readFloat());
    }

    public void writeByte(int value) {
        try {
            data.writeByte(value);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    public void writeBoolean(boolean value) {
        try {
            data.writeBoolean(value);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    public void writeInt(int value) {
        try {
            data.writeInt(value);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    public void writeLong(long value) {
        try {
            data.writeLong(value);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    public void writeFloat(float value) {
        try {
            data.writeFloat(value);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    public void writeString(String value) {
        try {
            byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
            data.writeShort(bytes.length);
            data.write(bytes);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    public void writeVec3(Vector3f value) {
        writeFloat(value.x());
        writeFloat(value.y());
        writeFloat(value.z());
    }

    public int remaining() {
        try {
            return in.available();
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    public byte[] toByteArray() {
        try {
            data.flush();
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
        return out.toByteArray();
    }

    @Override
    public void close() throws Exception {
        if (in != null) {
            in.close();
        }
        if (data != null) {
            data.close();
        }
    }
}
