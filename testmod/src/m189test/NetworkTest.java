package m189test;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.reflect.Field;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/**
 * Pings a fake server on localhost with the game's own server-list pinger: Netty 4.0 on the current JDK, the 1.8
 * protocol framing, packet classes and status JSON parsing, i.e. everything a multiplayer connection starts with.
 */
final class NetworkTest {
    private static final String MOTD = "m189 network test";

    static void run() {
        try (ServerSocket server = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            server.setSoTimeout(10000);
            final ServerSocket listening = server;
            final String[] serverError = {null};
            Thread fake = new Thread(new Runnable() {
                public void run() {
                    try {
                        serve(listening);
                    } catch (Throwable t) {
                        serverError[0] = String.valueOf(t);
                    }
                }
            }, "m189test fake server");
            fake.setDaemon(true);
            fake.start();

            net.minecraftforge.fml.client.FMLClientHandler.instance().setupServerList();
            Class<?> dataClass = Class.forName("net.minecraft.client.multiplayer.ServerData");
            Object data = dataClass.getConstructor(String.class, String.class, boolean.class)
                    .newInstance("test", "127.0.0.1:" + server.getLocalPort(), false);
            Class<?> pingerClass = Class.forName("net.minecraft.client.network.OldServerPinger");
            Object pinger = pingerClass.getConstructor().newInstance();
            pingerClass.getMethod("func_147224_a", dataClass).invoke(pinger, data);

            Field motd = dataClass.getField("field_78843_d");
            Field ping = dataClass.getField("field_78844_e");
            Field players = dataClass.getField("field_78846_c");
            long deadline = System.currentTimeMillis() + 10000;
            while ((Long) ping.get(data) < 0 && System.currentTimeMillis() < deadline) {
                pingerClass.getMethod("func_147223_a").invoke(pinger);
                Thread.sleep(20);
            }
            pingerClass.getMethod("func_147226_b").invoke(pinger);
            fake.join(2000);

            String gotMotd = String.valueOf(motd.get(data));
            String gotPlayers = String.valueOf(players.get(data));
            long gotPing = (Long) ping.get(data);
            boolean ok = serverError[0] == null && gotMotd.contains(MOTD) && gotPlayers.contains("3") && gotPing >= 0;
            System.out.println("[m189test] RESULT network-ping " + (ok ? "PASS" : "FAIL") + " motd=\"" + gotMotd
                    + "\" players=\"" + gotPlayers + "\" ping=" + gotPing + "ms"
                    + (serverError[0] != null ? " server=" + serverError[0] : ""));
        } catch (Throwable t) {
            System.out.println("[m189test] RESULT network-ping FAIL " + t);
            t.printStackTrace();
        }
    }

    private static void serve(ServerSocket server) throws IOException {
        try (Socket socket = server.accept()) {
            socket.setSoTimeout(10000);
            DataInputStream in = new DataInputStream(socket.getInputStream());
            OutputStream out = socket.getOutputStream();
            expectPacket(in, 0);
            expectPacket(in, 0);
            String json = "{\"version\":{\"name\":\"1.8.9\",\"protocol\":47},"
                    + "\"players\":{\"max\":20,\"online\":3},\"description\":{\"text\":\"" + MOTD + "\"}}";
            ByteArrayOutputStream status = new ByteArrayOutputStream();
            writeVarInt(status, 0);
            byte[] text = json.getBytes(StandardCharsets.UTF_8);
            writeVarInt(status, text.length);
            status.write(text);
            sendFrame(out, status.toByteArray());

            byte[] pingFrame = expectPacket(in, 1);
            sendFrame(out, pingFrame);
            socket.getInputStream().read();
        }
    }

    private static byte[] expectPacket(DataInputStream in, int id) throws IOException {
        byte[] frame = new byte[readVarInt(in)];
        in.readFully(frame);
        if (frame.length == 0 || frame[0] != id) {
            throw new IOException("expected packet " + id + ", got " + (frame.length == 0 ? "empty" : frame[0]));
        }
        return frame;
    }

    private static void sendFrame(OutputStream out, byte[] payload) throws IOException {
        ByteArrayOutputStream frame = new ByteArrayOutputStream();
        writeVarInt(frame, payload.length);
        frame.write(payload);
        new DataOutputStream(out).write(frame.toByteArray());
        out.flush();
    }

    private static int readVarInt(InputStream in) throws IOException {
        int value = 0;
        for (int shift = 0; shift < 35; shift += 7) {
            int b = in.read();
            if (b < 0) {
                throw new IOException("connection closed");
            }
            value |= (b & 0x7f) << shift;
            if ((b & 0x80) == 0) {
                return value;
            }
        }
        throw new IOException("varint too long");
    }

    private static void writeVarInt(OutputStream out, int value) throws IOException {
        while ((value & ~0x7f) != 0) {
            out.write((value & 0x7f) | 0x80);
            value >>>= 7;
        }
        out.write(value);
    }
}
