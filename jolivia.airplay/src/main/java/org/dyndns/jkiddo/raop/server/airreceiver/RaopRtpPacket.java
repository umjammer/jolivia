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

import io.netty.buffer.ByteBuf;


/**
 * Base class for the various RTP packet types of RAOP/AirTunes
 */
public abstract class RaopRtpPacket extends RtpPacket {

    protected RaopRtpPacket(int length) {
        super(length);
        setVersion((byte) 2);
    }

    protected RaopRtpPacket(ByteBuf buffer, int minimumSize) throws ProtocolException {
        super(buffer, minimumSize);
    }

    protected RaopRtpPacket(ByteBuf buffer) {
        super(buffer);
    }

    /**
     * Reads an 32-bit unsigned integer from a channel buffer
     *
     * @param buffer the channel buffer
     * @param index  the start index
     * @return the integer, as long to preserve the original sign
     */
    public static long getBeUInt(ByteBuf buffer, int index) {
        return ((buffer.getByte(index + 0) & 0xffL) << 24) | ((buffer.getByte(index + 1) & 0xffL) << 16) | ((buffer.getByte(index + 2) & 0xffL) << 8) | ((buffer.getByte(index + 3) & 0xffL) << 0);
    }

    /**
     * Writes an 32-bit unsigned integer to a channel buffer
     *
     * @param buffer the channel buffer
     * @param index  the start index
     * @param value  the integer, as long to preserve the original sign
     */
    public static void setBeUInt(ByteBuf buffer, int index, long value) {
        assert (value & ~0xffffffffL) == 0;
        buffer.setByte(index + 0, (int) ((value & 0xff000000L) >> 24));
        buffer.setByte(index + 1, (int) ((value & 0x00ff0000L) >> 16));
        buffer.setByte(index + 2, (int) ((value & 0x0000ff00L) >> 8));
        buffer.setByte(index + 3, (int) ((value & 0x000000ffL) >> 0));
    }

    /**
     * Reads an 16-bit unsigned integer from a channel buffer
     *
     * @param buffer the channel buffer
     * @param index  the start index
     * @return the short, as int to preserve the original sign
     */
    public static int getBeUInt16(ByteBuf buffer, int index) {
        return (int) (((buffer.getByte(index + 0) & 0xffL) << 8) | ((buffer.getByte(index + 1) & 0xffL) << 0));
    }

    /**
     * Writes an 16-bit unsigned integer to a channel buffer
     *
     * @param buffer the channel buffer
     * @param index  the start index
     * @param value  the short, as int to preserve the original sign
     */
    public static void setBeUInt16(ByteBuf buffer, int index, int value) {
        assert (value & ~0xffffL) == 0;
        buffer.setByte(index + 0, (int) ((value & 0xff00L) >> 8));
        buffer.setByte(index + 1, (int) ((value & 0x00ffL) >> 0));
    }

    /**
     * Represents an NTP time stamp, i.e. an amount of seconds since 1900-01-01 00:00:00.000. The value is internally represented as a 64-bit fixed point number with 32 fractional bits.
     */
    public static final class NtpTime {

        public static final int Length = 8;

        private final ByteBuf m_buffer;

        private NtpTime(ByteBuf buffer) {
            assert buffer.capacity() == Length;
            m_buffer = buffer;
        }

        public long getSeconds() {
            return getBeUInt(m_buffer, 0);
        }

        public void setSeconds(long seconds) {
            setBeUInt(m_buffer, 0, seconds);
        }

        public long getFraction() {
            return getBeUInt(m_buffer, 4);
        }

        public void setFraction(long fraction) {
            setBeUInt(m_buffer, 4, fraction);
        }

        public double getDouble() {
            return getSeconds() + (double) getFraction() / 0x100000000L;
        }

        public void setDouble(double v) {
            setSeconds((long) v);
            setFraction((long) (0x100000000L * (v - Math.floor(v))));
        }
    }

    /**
     * Base class for {@link TimingRequest} and {@link TimingResponse}
     */
    public static class Timing extends RaopRtpPacket {

        public static final int Length = RaopRtpPacket.Length + 4 + 8 + 8 + 8;

        protected Timing() {
            super(Length);
            setMarker(true);
            setSequence(7);
        }

        protected Timing(ByteBuf buffer, int minimumSize) throws ProtocolException {
            super(buffer, minimumSize);
        }

        /**
         * The time at which the {@link TimingRequest} was send. Copied into {@link TimingResponse} when iTunes/iOS responds to a {@link TimingRequest}
         *
         * @return
         */
        public NtpTime getReferenceTime() {
            return new NtpTime(getBuffer().slice(RaopRtpPacket.Length + 4, 8));
        }

        /**
         * The time at which a {@link TimingRequest} was received. Filled out by iTunes/iOS.
         *
         * @return
         */
        public NtpTime getReceivedTime() {
            return new NtpTime(getBuffer().slice(RaopRtpPacket.Length + 12, 8));
        }

        /**
         * The time at which a {@link TimingResponse} was sent as an response to a {@link TimingRequest}
         *
         * @return
         */
        public NtpTime getSendTime() {
            return new NtpTime(getBuffer().slice(RaopRtpPacket.Length + 20, 8));
        }

        @Override
        public String toString() {

            String s = super.toString() +
                    " " +
                    "ref=" +
                    getReferenceTime().getDouble() +
                    " " +
                    "recv=" +
                    getReceivedTime().getDouble() +
                    " " +
                    "send=" +
                    getSendTime().getDouble();

            return s;
        }
    }

    /**
     * Time synchronization request.
     * <p>
     * Sent by the target (AirPort Express/AirReceiver) on the timing channel. Used to synchronize to the source's clock.
     * <p>
     * The sequence number must always be 7, otherwise at least iOS ignores the packet.
     */
    public static final class TimingRequest extends Timing {

        public static final byte PayloadType = 0x52;

        public TimingRequest() {
            setPayloadType(PayloadType);
        }

        private TimingRequest(ByteBuf buffer) throws ProtocolException {
            super(buffer, Length);
        }
    }

    /**
     * Time synchronization response.
     * <p>
     * Sent by the source (iTunes/iOS) on the timing channel. Used to synchronize to the source's clock.
     * <p>
     * The sequence should match the request's sequence, which is always 7.
     */
    public static final class TimingResponse extends Timing {

        public static final byte PayloadType = 0x53;

        public TimingResponse() {
            setPayloadType(PayloadType);
        }

        private TimingResponse(ByteBuf buffer) throws ProtocolException {
            super(buffer, Length);
        }
    }

    /**
     * Synchronization Requests.
     * <p>
     * Sent by the source (iTunes/iOs) on the control channel. Used to translate RTP time stamps (frame time) into the source's time (seconds time) and from there into the target's time (provided that the two are synchronized using {@link TimingRequest} and {@link TimingResponse}.
     */
    public static final class Sync extends RaopRtpPacket {

        public static final byte PayloadType = 0x54;
        public static final int Length = RaopRtpPacket.Length + 4 + 8 + 4;

        public Sync() {
            super(Length);
            setPayloadType(PayloadType);
        }

        private Sync(ByteBuf buffer) throws ProtocolException {
            super(buffer, Length);
        }

        /**
         * Gets the source's RTP time at which the sync packet was send with the latency taken into account. (i.e. the RTP time stamp of the packet supposed to be played back at {@link #getTime()}).
         *
         * @return the source's RTP time corresponding to {@link #getTime()} minus the latency
         */
        public long getTimeStampMinusLatency() {
            return getBeUInt(getBuffer(), RaopRtpPacket.Length);
        }

        /**
         * Sets the source's RTP time at which the sync packet was send with the latency taken into account. (i.e. the RTP time stamp of the packet supposed to be played back at {@link #getTime()}).
         *
         * @return the source's RTP time corresponding to {@link #getTime()} minus the latency
         */
        public void setTimeStampMinusLatency(long value) {
            setBeUInt(getBuffer(), RaopRtpPacket.Length, value);
        }

        /**
         * The source's NTP time at which the sync packet was send
         *
         * @return the source's NTP time corresponding to the RTP time returned by {@link #getTimeStamp()}
         */
        public NtpTime getTime() {
            return new NtpTime(getBuffer().slice(RaopRtpPacket.Length + 4, 8));
        }

        /**
         * Gets the current RTP time (frame time) at which the sync packet was sent, <b>disregarding</b> the latency. (i.e. approximately the RTP time stamp of the packet sent at {@link #getTime()})
         *
         * @return the source's RTP time corresponding to {@link #getTime()}
         */
        public long getTimeStamp() {
            return getBeUInt(getBuffer(), RaopRtpPacket.Length + 4 + 8);
        }

        /**
         * Sets the current RTP time (frame time) at which the sync packet was sent, <b>disregarding</b> the latency. (i.e. approximately the RTP time stamp of the packet sent at {@link #getTime()})
         *
         * @param value the source's RTP time corresponding to {@link #getTime()}
         */
        public void setTimeStamp(long value) {
            setBeUInt(getBuffer(), RaopRtpPacket.Length + 4 + 8, value);
        }

        @Override
        public String toString() {

            String s = super.toString() +
                    " " +
                    "ts-lat=" +
                    getTimeStampMinusLatency() +
                    " " +
                    "ts=" +
                    getTimeStamp() +
                    " " +
                    "time=" +
                    getTime().getDouble();

            return s;
        }
    }

    /**
     * Retransmit request.
     * <p>
     * Sent by the target (Airport Express/AirReceiver) on the control channel. Used to let the source know about missing packets.
     * <p>
     * The source is supposed to respond by re-sending the packets with sequence numbers {@link #getSequenceFirst()} to {@link #getSequenceFirst()} + {@link #getSequenceCount()}.
     * <p>
     * The retransmit responses are sent on the <b>control</b> channel, and use packet format {@link AudioRetransmit} instead of {@link AudioTransmit}.
     */
    public static final class RetransmitRequest extends RaopRtpPacket {

        public static final byte PayloadType = 0x55;
        public static final int Length = RaopRtpPacket.Length + 4;

        public RetransmitRequest() {
            super(Length);
            setPayloadType(PayloadType);
            setMarker(true);
            setSequence(1);
        }

        private RetransmitRequest(ByteBuf buffer) throws ProtocolException {
            super(buffer, Length);
        }

        /**
         * Gets the sequence number of the first missing packet
         *
         * @return sequence number
         */
        public int getSequenceFirst() {
            return getBeUInt16(getBuffer(), RaopRtpPacket.Length);
        }

        /**
         * Sets the sequence number of the first missing packet
         *
         * @param value sequence number
         */
        public void setSequenceFirst(int value) {
            setBeUInt16(getBuffer(), RaopRtpPacket.Length, value);
        }

        /**
         * Gets the number of missing packets
         *
         * @return number of missing packets
         */
        public int getSequenceCount() {
            return getBeUInt16(getBuffer(), RaopRtpPacket.Length + 2);
        }

        /**
         * Sets the number of missing packets
         *
         * @param value number of missing packets
         */
        public void setSequenceCount(int value) {
            setBeUInt16(getBuffer(), RaopRtpPacket.Length + 2, value);
        }

        @Override
        public String toString() {

            String s = super.toString() +
                    " " +
                    "first=" +
                    getSequenceFirst() +
                    " " +
                    "count=" +
                    getSequenceCount();

            return s;
        }
    }

    /**
     * Base class for {@link AudioTransmit} and {@link AudioRetransmit}.
     */
    public static abstract class Audio extends RaopRtpPacket {

        public Audio(int length) {
            super(length);
        }

        protected Audio(ByteBuf buffer, int minimumSize) throws ProtocolException {
            super(buffer, minimumSize);
        }

        /**
         * Gets the packet's RTP time stamp (frame time)
         *
         * @return RTP timestamp in frames
         */
        abstract public long getTimeStamp();

        /**
         * Gets the packet's RTP time stamp (frame time)
         *
         * @param timeStamp RTP timestamp in frames
         */
        abstract public void setTimeStamp(long timeStamp);

        /**
         * Unknown, seems to be always zero
         */
        abstract public long getSSrc();

        /**
         * Unknown, seems to be always zero
         */
        abstract public void setSSrc(long sSrc);

        /**
         * ByteBuf containing the audio data
         *
         * @return channel buffer containing audio data
         */
        abstract public ByteBuf getPayload();
    }

    /**
     * Audio data transmission.
     * <p>
     * Sent by the source (iTunes/iOS) on the audio channel.
     */
    public static final class AudioTransmit extends Audio {

        public static final byte PayloadType = 0x60;
        public static final int Length = RaopRtpPacket.Length + 4 + 4;

        public AudioTransmit(int payloadLength) {
            super(Length + payloadLength);
            assert payloadLength >= 0;

            setPayloadType(PayloadType);
        }

        private AudioTransmit(ByteBuf buffer) throws ProtocolException {
            super(buffer, Length);
        }

        @Override
        public long getTimeStamp() {
            return getBeUInt(getBuffer(), RaopRtpPacket.Length);
        }

        @Override
        public void setTimeStamp(long timeStamp) {
            setBeUInt(getBuffer(), RaopRtpPacket.Length, timeStamp);
        }

        @Override
        public long getSSrc() {
            return getBeUInt(getBuffer(), RaopRtpPacket.Length + 4);
        }

        @Override
        public void setSSrc(long sSrc) {
            setBeUInt(getBuffer(), RaopRtpPacket.Length + 4, sSrc);
        }

        @Override
        public ByteBuf getPayload() {
            return getBuffer().slice(Length, getLength() - Length);
        }

        @Override
        public String toString() {

            String s = super.toString() +
                    " " +
                    "ts=" +
                    getTimeStamp() +
                    " " +
                    "ssrc=" +
                    getSSrc() +
                    " " +
                    "<" +
                    getPayload().capacity() +
                    " bytes payload>";

            return s;
        }
    }

    /**
     * Audio data re-transmission.
     * <p>
     * Sent by the source (iTunes/iOS) on the control channel in response to {@link RetransmitRequest}.
     */
    public static final class AudioRetransmit extends Audio {

        public static final byte PayloadType = 0x56;
        public static final int Length = RaopRtpPacket.Length + 4 + 4 + 4;

        public AudioRetransmit(int payloadLength) {
            super(Length + payloadLength);
            assert payloadLength >= 0;

            setPayloadType(PayloadType);
        }

        private AudioRetransmit(ByteBuf buffer) throws ProtocolException {
            super(buffer, Length);
        }

        /**
         * First two bytes after RTP header
         */
        public int getUnknown2Bytes() {
            return getBeUInt16(getBuffer(), RaopRtpPacket.Length);
        }

        /**
         * First two bytes after RTP header
         */
        public void setUnknown2Bytes(int b) {
            setBeUInt16(getBuffer(), RaopRtpPacket.Length, b);
        }

        /**
         * This is to be the sequence of the original packet (i.e., the sequence we requested to be retransmitted).
         */
        public int getOriginalSequence() {
            return getBeUInt16(getBuffer(), RaopRtpPacket.Length + 2);
        }

        /**
         * This seems is the sequence of the original packet (i.e., the sequence we requested to be retransmitted).
         */
        public void setOriginalSequence(int seq) {
            setBeUInt16(getBuffer(), RaopRtpPacket.Length + 2, seq);
        }

        @Override
        public long getTimeStamp() {
            return getBeUInt(getBuffer(), RaopRtpPacket.Length + 4);
        }

        @Override
        public void setTimeStamp(long timeStamp) {
            setBeUInt(getBuffer(), RaopRtpPacket.Length + 4, timeStamp);
        }

        @Override
        public long getSSrc() {
            return getBeUInt(getBuffer(), RaopRtpPacket.Length + 4 + 4);
        }

        @Override
        public void setSSrc(long sSrc) {
            setBeUInt(getBuffer(), RaopRtpPacket.Length + 4 + 4, sSrc);
        }

        @Override
        public ByteBuf getPayload() {
            return getBuffer().slice(Length, getLength() - Length);
        }

        @Override
        public String toString() {

            String s = super.toString() +
                    " " +
                    "?=" +
                    getUnknown2Bytes() +
                    " " +
                    "oseq=" +
                    getOriginalSequence() +
                    " " +
                    "ts=" +
                    getTimeStamp() +
                    " " +
                    "ssrc=" +
                    getSSrc() +
                    " " +
                    "<" +
                    getPayload().capacity() +
                    " bytes payload>";

            return s;
        }
    }

    /**
     * Creates an RTP packet from a {@link ByteBuf}, using the sub-class of {@link RaopRtpPacket} indicated by the packet's {@link #getPayloadType()}
     *
     * @param buffer ByteBuf containing the packet
     * @return Instance of one of the sub-classes of {@link RaopRtpPacket}
     * @throws ProtocolException if the packet is invalid.
     */
    public static RaopRtpPacket decode(ByteBuf buffer) throws ProtocolException {
        RtpPacket rtpPacket = new RtpPacket(buffer, Length);

        return switch (rtpPacket.getPayloadType()) {
            case TimingRequest.PayloadType -> new TimingRequest(buffer);
            case TimingResponse.PayloadType -> new TimingResponse(buffer);
            case Sync.PayloadType -> new Sync(buffer);
            case RetransmitRequest.PayloadType -> new RetransmitRequest(buffer);
            case AudioRetransmit.PayloadType -> new AudioRetransmit(buffer);
            case AudioTransmit.PayloadType -> new AudioTransmit(buffer);
            default -> throw new ProtocolException("Invalid PayloadType " + rtpPacket.getPayloadType());
        };
    }

}
