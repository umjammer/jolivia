package org.dyndns.jkiddo.sound;

import java.io.IOException;
import java.nio.file.Path;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.UnsupportedAudioFileException;


/**
 * Decodes an audio file by java sound. mp4 (aac, alac) and mp3 are done by the service providers
 * vavi-sound-aac, vavi-sound-alac and mp3spi.
 */
final class PcmDecoder {

    private PcmDecoder() {
    }

    /** @param target 16bit signed pcm */
    static AudioInputStream decode(Path file, AudioFormat target) throws IOException {
        AudioInputStream encoded = null;
        try {
            encoded = AudioSystem.getAudioInputStream(file.toFile());
            AudioInputStream decoded = toPcm(encoded);
            return decoded.getFormat().matches(target) ? decoded : AudioSystem.getAudioInputStream(target, decoded);
        } catch (UnsupportedAudioFileException | IllegalArgumentException e) {
            if (encoded != null)
                encoded.close();
            throw new IOException("could not decode the song: " + e.getMessage(), e);
        }
    }

    private static AudioInputStream toPcm(AudioInputStream in) {
        AudioFormat format = in.getFormat();
        if (format.getEncoding().equals(AudioFormat.Encoding.PCM_SIGNED))
            return in;
        // the actual format is up to the decoder
        AudioInputStream decoded = AudioSystem.getAudioInputStream(AudioFormat.Encoding.PCM_SIGNED, in);
        AudioFormat actual = decoded.getFormat();
        if (format.getEncoding().toString().equals("ALAC") && format.getSampleSizeInBits() == 24 && actual.getSampleSizeInBits() == 16)
            // vavi-sound-alac 0.3.7 tells 16bit even if it decodes to 24bit, that would be a loud noise
            return new AudioInputStream(decoded, new AudioFormat(actual.getSampleRate(), format.getSampleSizeInBits(),
                                                                 actual.getChannels(), true, actual.isBigEndian()),
                                        AudioSystem.NOT_SPECIFIED);
        return decoded;
    }
}
