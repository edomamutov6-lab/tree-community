package kg.ec.treecommunity;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;

/**
 * Small sound effects generated in code, so no audio files are needed.
 */
public final class Sound {

    private static final float RATE = 44100f;

    private Sound() {
    }

    /** Two-note chime: your friend watered the tree. */
    public static void chime() {
        play(new double[]{880, 1320}, 0.14);
    }

    /** Short soft blip: you watered the tree. */
    public static void splash() {
        play(new double[]{660, 990}, 0.06);
    }

    /** Phone-style ring, repeated while a call is waiting to be answered. */
    public static void ring() {
        play(new double[]{784, 988, 784, 988}, 0.12);
    }

    private static void play(double[] notes, double secondsPerNote) {
        Thread t = new Thread(() -> {
            try {
                AudioFormat format = new AudioFormat(RATE, 16, 1, true, false);
                int perNote = (int) (RATE * secondsPerNote);
                byte[] data = new byte[perNote * notes.length * 2];
                int k = 0;
                for (double freq : notes) {
                    for (int i = 0; i < perNote; i++) {
                        // fade in/out over 10 ms so there are no clicks
                        double envelope = Math.min(1.0, Math.min(i, perNote - i) / (RATE * 0.01));
                        short v = (short) (Math.sin(2 * Math.PI * freq * i / RATE) * envelope * 0.3 * Short.MAX_VALUE);
                        data[k++] = (byte) v;
                        data[k++] = (byte) (v >> 8);
                    }
                }
                try (SourceDataLine line = AudioSystem.getSourceDataLine(format)) {
                    line.open(format);
                    line.start();
                    line.write(data, 0, data.length);
                    line.drain();
                }
            } catch (Exception ignored) {
                // no speakers available: just stay silent
            }
        }, "sound");
        t.setDaemon(true);
        t.start();
    }
}
