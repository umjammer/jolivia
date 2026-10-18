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

import java.util.logging.Logger;

import io.netty.channel.Channel;
import io.netty.channel.ChannelDuplexHandler;
import io.netty.channel.ChannelHandler.Sharable;
import io.netty.channel.ChannelHandlerContext;


/**
 * Handles RTP timing.
 * <p>
 * Keeps track of the offset between the local audio clock and the remote clock, and uses the information to re-sync the audio output queue upon receiving a sync packet.
 */
@Sharable
public class RaopRtpTimingHandler extends ChannelDuplexHandler {

    private static final Logger LOGGER = Logger.getLogger(RaopRtpTimingHandler.class.getName());

    /**
     * Number of seconds between {@link TimingRequester}s.
     */
    public static final double TimeRequestInterval = 0.2;

    /**
     * Thread which sends out {@link TimingRequester}s.
     */
    private class TimingRequester implements Runnable {

        private final Channel m_channel;

        public TimingRequester(Channel channel) {
            m_channel = channel;
        }

        @Override
        public void run() {
            while (!Thread.currentThread().isInterrupted()) {
                RaopRtpPacket.TimingRequest timingRequestPacket = new RaopRtpPacket.TimingRequest();
                timingRequestPacket.getReceivedTime().setDouble(0); /* Set by the source */
                timingRequestPacket.getReferenceTime().setDouble(0); /* Set by the source */
                timingRequestPacket.getSendTime().setDouble(m_audioClock.getNowSecondsTime());

                m_channel.writeAndFlush(timingRequestPacket);
                try {
                    Thread.sleep(Math.round(TimeRequestInterval * 1000));
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        }
    }

    /**
     * Audio time source
     */
    private final AudioClock m_audioClock;

    /**
     * Exponential averager used to smooth the remote seconds offset
     */
    private final RunningExponentialAverage m_remoteSecondsOffset = new RunningExponentialAverage();

    /**
     * The {@link TimingRequester} thread.
     */
    private Thread m_synchronizationThread;

    public RaopRtpTimingHandler(AudioClock audioClock) {
        m_audioClock = audioClock;
    }

    @Override
    public void channelActive(ChannelHandlerContext ctx) throws Exception {
        stopSynchronizationThread();

        /* Start synchronization thread if it isn't already running */
        if (m_synchronizationThread == null) {
            m_synchronizationThread = new Thread(new TimingRequester(ctx.channel()));
            m_synchronizationThread.setDaemon(true);
            m_synchronizationThread.setName("Time Synchronizer");
            m_synchronizationThread.start();
            LOGGER.fine("Time synchronizer started");
        }

        super.channelActive(ctx);
    }

    @Override
    public void channelInactive(ChannelHandlerContext ctx) throws Exception {
        stopSynchronizationThread();
        super.channelInactive(ctx);
    }

    private synchronized void stopSynchronizationThread() {
        if (m_synchronizationThread != null)
            m_synchronizationThread.interrupt();
    }

    @Override
    public void channelRead(ChannelHandlerContext ctx, Object msg) throws Exception {
        if (msg instanceof RaopRtpPacket.Sync sync)
            syncReceived(sync);
        else if (msg instanceof RaopRtpPacket.TimingResponse timingResponse)
            timingResponseReceived(timingResponse);

        super.channelRead(ctx, msg);
    }

    private synchronized void timingResponseReceived(RaopRtpPacket.TimingResponse timingResponsePacket) {
        double localReceiveSecondsTime = m_audioClock.getNowSecondsTime();

        /*
         * Compute remove seconds offset, assuming that the transmission times of the timing requests and the timing response are equal
         */
        double localSecondsTime = localReceiveSecondsTime * 0.5 + timingResponsePacket.getReferenceTime().getDouble() * 0.5;
        double remoteSecondsTime = timingResponsePacket.getReceivedTime().getDouble() * 0.5 + timingResponsePacket.getSendTime().getDouble() * 0.5;
        double remoteSecondsOffset = remoteSecondsTime - localSecondsTime;

        /*
         * Compute the overall transmission time, and use that to compute a weight of the remoteSecondsOffset we just computed. The idea here is that the quality of the estimate depends on the difference between the transmission times of request and response. We cannot measure those independently, but since they're obviously bound by the total transmission time (request + response), which we <b>can</b> measure, we can use that to judge the quality. The constants are picked such that the weight is never larger than 1e-3, and starts to decrease rapidly for transmission times significantly larger than 1ms.
         */
        double localInterval = localReceiveSecondsTime - timingResponsePacket.getReferenceTime().getDouble();
        double remoteInterval = timingResponsePacket.getSendTime().getDouble() - timingResponsePacket.getReceivedTime().getDouble();
        double transmissionTime = Math.max(localInterval - remoteInterval, 0);
        double weight = 1e-6 / (transmissionTime + 1e-3);

        /* Update exponential average */
        double remoteSecondsOffsetPrevious = !m_remoteSecondsOffset.isEmpty() ? m_remoteSecondsOffset.get() : 0.0;
        m_remoteSecondsOffset.add(remoteSecondsOffset, weight);
        double secondsTimeAdjustment = m_remoteSecondsOffset.get() - remoteSecondsOffsetPrevious;

        LOGGER.finest("Timing response with weight " + weight + " indicated offset " + remoteSecondsOffset + " thereby adjusting the averaged offset by " + secondsTimeAdjustment + " leading to the new averaged offset " + m_remoteSecondsOffset.get());
    }

    private synchronized void syncReceived(RaopRtpPacket.Sync syncPacket) {
        if (!m_remoteSecondsOffset.isEmpty()) {
            /*
             * If the times are synchronized, we can correct for the transmission time of the sync packet since it contains the time it was sent as a source's NTP time.
             */
            m_audioClock.setFrameTime(syncPacket.getTimeStampMinusLatency(), convertRemoteToLocalSecondsTime(syncPacket.getTime().getDouble()));
        } else {
            /*
             * If the times aren't yet synchronized, we simply assume the sync packet's transmission time is zero.
             */
            m_audioClock.setFrameTime(syncPacket.getTimeStampMinusLatency(), 0.0);
            LOGGER.warning("Times synchronized, cannot correct latency of sync packet");
        }
    }

    /**
     * Convert remote NTP time (in seconds) to local NTP time (in seconds), using the offset obtain from the TimingRequest/TimingResponse packets.
     *
     * @param remoteSecondsTime remote NTP time
     * @return local NTP time
     */
    private double convertRemoteToLocalSecondsTime(double remoteSecondsTime) {
        return remoteSecondsTime - m_remoteSecondsOffset.get();
    }
}
