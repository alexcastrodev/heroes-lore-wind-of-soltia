package dev.soltia.port.audio;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import javax.sound.midi.MidiSystem;
import javax.sound.midi.MidiUnavailableException;
import javax.sound.midi.Sequence;
import javax.sound.midi.Sequencer;

public final class LoopingMidiPlayer implements AutoCloseable {
    private final Sequencer sequencer;

    private LoopingMidiPlayer(Sequencer sequencer) {
        this.sequencer = sequencer;
    }

    public static LoopingMidiPlayer open(InputStream midiStream) throws Exception {
        try (InputStream buffered = new BufferedInputStream(midiStream)) {
            Sequence sequence = MidiSystem.getSequence(buffered);
            Sequencer sequencer = MidiSystem.getSequencer();
            if (sequencer == null) {
                throw new MidiUnavailableException("No MIDI sequencer available");
            }
            sequencer.open();
            sequencer.setSequence(sequence);
            sequencer.setLoopCount(Sequencer.LOOP_CONTINUOUSLY);
            return new LoopingMidiPlayer(sequencer);
        }
    }

    public boolean isRunning() {
        return sequencer.isRunning();
    }

    public void play() {
        if (!sequencer.isRunning()) {
            sequencer.start();
        }
    }

    public void stop() {
        if (sequencer.isRunning()) {
            sequencer.stop();
        }
        sequencer.setTickPosition(0L);
    }

    public void restart() {
        stop();
        play();
    }

    @Override
    public void close() throws IOException {
        stop();
        sequencer.close();
    }
}
