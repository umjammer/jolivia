/*
 * This file is part of AirReceiver.
 *
 * AirReceiver is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * AirReceiver is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with AirReceiver.  If not, see <http://www.gnu.org/licenses/>.
 */

package org.dyndns.jkiddo.raop.server.airreceiver;

import java.util.Arrays;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.sound.sampled.AudioFormat;

import com.beatofthedrum.alacdecoder.Alac;
import io.netty.channel.ChannelHandler.Sharable;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;


/**
 * Decodes the ALAC audio data in incoming audio packets to big endian unsigned PCM.
 * Also serves as an {@link AudioStreamInformationProvider} This class assumes that
 * ALAC requires no inter-packet state - it doesn't make any effort to feed the packets to ALAC in the correct order.
 */
@Sharable
public class RaopRtpAudioAlacDecodeHandler extends ChannelInboundHandlerAdapter implements AudioStreamInformationProvider {

    private static final Logger logger = Logger.getLogger(RaopRtpAudioAlacDecodeHandler.class.getName());

    //
    // There are the indices into the SDP format options at which the sessions appear
    //

    public static final int FormatOptionSamplesPerFrame = 0;
    public static final int FormatOption7a = 1;
    public static final int FormatOptionBitsPerSample = 2;
    public static final int FormatOptionRiceHistoryMult = 3;
    public static final int FormatOptionRiceInitialHistory = 4;
    public static final int FormatOptionRiceKModifier = 5;
    public static final int FormatOption7f = 6;
    public static final int FormatOption80 = 7;
    public static final int FormatOption82 = 8;
    public static final int FormatOption86 = 9;
    public static final int FormatOption8a_rate = 10;

    /**
     * The {@link AudioFormat} that corresponds to the output produced by the decoder
     */
    private static final AudioFormat AudioOutputFormat = new AudioFormat(44100, 16, 2, false, true);

    /**
     * Number of samples per ALAC frame (packet). One sample here means *two* amplitues, one for the left channel and one for the right
     */
    private final int m_samplesPerFrame;

    /**
     * Decoder state
     */
    private final int[] fmtp = new int[12];

    /**
     * Creates an ALAC decoder instance from a list of format options as they appear in the SDP session announcement.
     *
     * @param formatOptions list of format options
     * @throws ProtocolException if the format options are invalid for ALAC
     */
    public RaopRtpAudioAlacDecodeHandler(String[] formatOptions) throws ProtocolException {
        m_samplesPerFrame = Integer.parseInt(formatOptions[FormatOptionSamplesPerFrame]);

        // We support only 16-bit ALAC
        int bitsPerSample = Integer.parseInt(formatOptions[FormatOptionBitsPerSample]);
        if (bitsPerSample != 16)
            throw new ProtocolException("Sample size must be 16, but was " + bitsPerSample);

        // We support only 44100 kHz
        int sampleRate = Integer.parseInt(formatOptions[FormatOption8a_rate]);
        if (sampleRate != 44100)
            throw new ProtocolException("Sample rate must be 44100, but was " + sampleRate);

        fmtp[1] = m_samplesPerFrame;
        fmtp[2] = Integer.parseInt(formatOptions[FormatOption7a]);
        fmtp[3] = bitsPerSample;
        fmtp[4] = Integer.parseInt(formatOptions[FormatOptionRiceHistoryMult]);
        fmtp[5] = Integer.parseInt(formatOptions[FormatOptionRiceInitialHistory]);
        fmtp[6] = Integer.parseInt(formatOptions[FormatOptionRiceKModifier]);
        fmtp[7] = Integer.parseInt(formatOptions[FormatOption7f]);
        fmtp[8] = Integer.parseInt(formatOptions[FormatOption80]);
        fmtp[9] = Integer.parseInt(formatOptions[FormatOption82]);
        fmtp[10] = Integer.parseInt(formatOptions[FormatOption86]);
        fmtp[11] = sampleRate;

        logger.log(Level.INFO, "Created ALAC decode for options " + Arrays.toString(formatOptions));
    }

    @Override
    public void channelRead(ChannelHandlerContext ctx, Object msg) throws Exception {
        ctx.fireChannelRead(decode(msg));
    }

    private synchronized Object decode(Object msg) throws Exception {
        if (!(msg instanceof RaopRtpPacket.Audio alacPacket))
            return msg;

        // The ALAC decode sometimes reads beyond the input's bounds (but later discards the data).
        // To alleviate, we allocate 3 spare bytes at input buffer's end.
        byte[] alacBytes = new byte[alacPacket.getPayload().capacity() + 3];
        alacPacket.getPayload().getBytes(0, alacBytes, 0, alacPacket.getPayload().capacity());

        // Decode ALAC to PCM
        int[] pcmSamples = new int[m_samplesPerFrame * 2];
        int pcmSamplesBytes = Alac.decodeFrame(fmtp, alacBytes, pcmSamples, m_samplesPerFrame);

        // decode_frame() returns the number of *bytes*, not samples!
        int pcmSamplesLength = pcmSamplesBytes / 4;
        Level level = Level.FINEST;
        if (logger.isLoggable(level))
            logger.log(level, "Decoded " + alacBytes.length + " bytes of ALAC audio data to " + pcmSamplesLength + " PCM samples");

        // Complain if the sender doesn't honor its commitment
        if (pcmSamplesLength != m_samplesPerFrame)
            throw new ProtocolException("Frame declared to contain " + m_samplesPerFrame + ", but contained " + pcmSamplesLength);

        // Assemble PCM audio packet from original packet header and decoded data.
        // The ALAC decode emits signed PCM samples as integers.
        // We store them as unsigned big endian integers in the packet.

        RaopRtpPacket.Audio pcmPacket;
        if (alacPacket instanceof RaopRtpPacket.AudioTransmit) {
            pcmPacket = new RaopRtpPacket.AudioTransmit(pcmSamplesLength * 4);
            alacPacket.getBuffer().getBytes(0, pcmPacket.getBuffer(), 0, RaopRtpPacket.AudioTransmit.Length);
        } else if (alacPacket instanceof RaopRtpPacket.AudioRetransmit) {
            pcmPacket = new RaopRtpPacket.AudioRetransmit(pcmSamplesLength * 4);
            alacPacket.getBuffer().getBytes(0, pcmPacket.getBuffer(), 0, RaopRtpPacket.AudioRetransmit.Length);
        } else
            throw new ProtocolException("Packet type " + alacPacket.getClass() + " is not supported by the ALAC decoder");

        for (int i = 0; i < pcmSamples.length; ++i) {
            // Convert sample to big endian unsigned integer PCM
            int pcmSampleUnsigned = pcmSamples[i] + 0x8000;

            pcmPacket.getPayload().setByte(2 * i, (pcmSampleUnsigned & 0xff00) >> 8);
            pcmPacket.getPayload().setByte(2 * i + 1, pcmSampleUnsigned & 0x00ff);
        }

        return pcmPacket;
    }

    @Override
    public AudioFormat getAudioFormat() {
        return AudioOutputFormat;
    }

    @Override
    public int getFramesPerPacket() {
        return m_samplesPerFrame;
    }

    @Override
    public double getPacketsPerSecond() {
        return getAudioFormat().getSampleRate() / (double) getFramesPerPacket();
    }
}
