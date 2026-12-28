package org.dyndns.jkiddo.sound;

import javax.sound.sampled.Mixer;
import javax.sound.sampled.spi.MixerProvider;


/**
 * Provides the {@link JoliviaMixer} whose reader is selected by the system property.
 */
public class JoliviaMixerProvider extends MixerProvider {

    private static final JoliviaMixer mixer = new JoliviaMixer();

    @Override
    public Mixer.Info[] getMixerInfo() {
        return new Mixer.Info[] {mixer.getMixerInfo()};
    }

    @Override
    public Mixer getMixer(Mixer.Info info) {
        // null means the default mixer, that should be the one of the system
        if (!mixer.getMixerInfo().equals(info))
            throw new IllegalArgumentException("mixer not supported: " + info);
        return mixer;
    }
}
