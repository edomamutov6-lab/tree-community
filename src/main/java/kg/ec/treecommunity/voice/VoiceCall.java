package kg.ec.treecommunity.voice;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.SourceDataLine;
import javax.sound.sampled.TargetDataLine;
import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.SocketTimeoutException;

/**
 * 1-to-1 voice call over UDP on the local network.
 * The microphone is recorded in 20 ms chunks and sent straight to the friend;
 * whatever arrives from the friend is played on the speakers.
 */
public class VoiceCall {

    public static final int PORT = 5556;

    // 16 kHz, 16-bit, mono: good enough for speech and small enough for any Wi-Fi.
    private static final AudioFormat FORMAT = new AudioFormat(16000f, 16, 1, true, false);
    private static final int CHUNK = 640; // 20 ms of audio

    private DatagramSocket socket;
    private TargetDataLine mic;
    private SourceDataLine speaker;
    private volatile boolean running;
    private volatile boolean muted;

    public boolean isRunning() {
        return running;
    }

    /** While muted, the microphone is still read but nothing is sent. */
    public void setMuted(boolean value) {
        muted = value;
    }

    public boolean isMuted() {
        return muted;
    }

    public synchronized void start(InetAddress peer) throws IOException, LineUnavailableException {
        if (running) return;

        socket = new DatagramSocket(PORT);
        socket.setSoTimeout(500);

        mic = AudioSystem.getTargetDataLine(FORMAT);
        mic.open(FORMAT, CHUNK * 4);
        mic.start();

        speaker = AudioSystem.getSourceDataLine(FORMAT);
        speaker.open(FORMAT, CHUNK * 8);
        speaker.start();

        running = true;

        Thread sender = new Thread(() -> {
            byte[] buf = new byte[CHUNK];
            while (running) {
                int n = mic.read(buf, 0, buf.length);
                if (n > 0 && !muted) {
                    try {
                        socket.send(new DatagramPacket(buf, n, peer, PORT));
                    } catch (IOException e) {
                        if (!running) break;
                    }
                }
            }
        }, "voice-sender");

        Thread receiver = new Thread(() -> {
            byte[] buf = new byte[CHUNK * 2];
            while (running) {
                DatagramPacket p = new DatagramPacket(buf, buf.length);
                try {
                    socket.receive(p);
                    speaker.write(p.getData(), 0, p.getLength());
                } catch (SocketTimeoutException ignored) {
                    // no audio right now, keep waiting
                } catch (IOException e) {
                    if (!running) break;
                }
            }
        }, "voice-receiver");

        sender.setDaemon(true);
        receiver.setDaemon(true);
        sender.start();
        receiver.start();
    }

    public synchronized void stop() {
        if (!running) return;
        running = false;
        if (mic != null) { mic.stop(); mic.close(); }
        if (speaker != null) { speaker.stop(); speaker.close(); }
        if (socket != null) socket.close();
    }
}
