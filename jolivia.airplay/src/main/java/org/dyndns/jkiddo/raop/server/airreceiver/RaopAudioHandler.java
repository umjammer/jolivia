/*
 * This file is part of AirReceiver.
 *
 * AirReceiver is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.

 * AirReceiver is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.

 * You should have received a copy of the GNU General Public License
 * along with AirReceiver.  If not, see <http://www.gnu.org/licenses/>.
 */

package org.dyndns.jkiddo.raop.server.airreceiver;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import javax.imageio.ImageIO;
import javax.ws.rs.core.HttpHeaders;

import org.dyndns.jkiddo.dmp.DmapInputStream;
import org.dyndns.jkiddo.dmp.ProtocolViolationException;
import org.dyndns.jkiddo.dmp.chunks.media.ListingItem;
import org.dyndns.jkiddo.raop.server.IPlayingInformation;
import org.dyndns.jkiddo.service.dmap.Util;
import org.jboss.netty.bootstrap.ConnectionlessBootstrap;
import org.jboss.netty.buffer.ChannelBuffers;
import org.jboss.netty.channel.Channel;
import org.jboss.netty.channel.ChannelHandler;
import org.jboss.netty.channel.ChannelHandlerContext;
import org.jboss.netty.channel.ChannelPipeline;
import org.jboss.netty.channel.ChannelStateEvent;
import org.jboss.netty.channel.Channels;
import org.jboss.netty.channel.FixedReceiveBufferSizePredictorFactory;
import org.jboss.netty.channel.MessageEvent;
import org.jboss.netty.channel.SimpleChannelDownstreamHandler;
import org.jboss.netty.channel.SimpleChannelUpstreamHandler;
import org.jboss.netty.channel.UpstreamMessageEvent;
import org.jboss.netty.channel.group.ChannelGroup;
import org.jboss.netty.channel.group.DefaultChannelGroup;
import org.jboss.netty.channel.socket.nio.NioDatagramChannelFactory;
import org.jboss.netty.handler.codec.http.DefaultHttpResponse;
import org.jboss.netty.handler.codec.http.HttpMethod;
import org.jboss.netty.handler.codec.http.HttpRequest;
import org.jboss.netty.handler.codec.http.HttpResponse;
import org.jboss.netty.handler.codec.rtsp.RtspResponseStatuses;
import org.jboss.netty.handler.codec.rtsp.RtspVersions;
import org.jboss.netty.handler.execution.ExecutionHandler;
import java.lang.System.Logger;

/**
 * Handles the configuration, creation and destruction of RTP channels.
 */
public class RaopAudioHandler extends SimpleChannelUpstreamHandler
{
	private static final Logger LOGGER = LoggerFactory.getLogger(RaopAudioHandler.class.getName());

	/**
	 * {@code Transport} header option format. Format of a single option is <br>
	 * {@code <name>=<value>} <br>
	 * format of the {@code Transport} header is <br>
	 * {@code <protocol>;<name1>=<value1>;<name2>=<value2>;...}
	 * <p>
	 * For RAOP/AirTunes, {@code <protocol>} is always {@code RTP/AVP/UDP}.
	 */
	private static final Pattern s_pattern_transportOption = Pattern.compile("^([A-Za-z0-9_-]+)(=(.*))?$");

	/**
	 * SET_PARAMETER syntax. Format is <br>
	 * {@code <parameter>: <value>}
	 * <p>
	 */
	private static final Pattern s_pattern_parameter = Pattern.compile("^([A-Za-z0-9_-]+): *(.*)$");

	/**
	 * SDP line. Format is <br>
	 * {@code
	 * <attribute>=<value>
	 * }
	 */
	private static final Pattern s_pattern_sdp_line = Pattern.compile("^([a-z])=(.*)$");

	/**
	 * SDP attribute {@code m}. Format is <br>
	 * {@code
	 * <media> <port> <transport> <formats>
	 * }
	 * <p>
	 * RAOP/AirTunes always required {@code <media>=audio, <transport>=RTP/AVP} and only a single format is allowed. The port is ignored.
	 */
	private static final Pattern s_pattern_sdp_m = Pattern.compile("^audio ([^ ]+) RTP/AVP ([0-9]+)$");

	/**
	 * SDP attribute {@code a}. Format is <br>
	 * {@code <flag>} <br>
	 * or <br>
	 * {@code <attribute>:<value>}
	 * <p>
	 * RAOP/AirTunes uses only the second case, with the attributes
	 * <ul>
	 * <li> {@code <attribute>=rtpmap}
	 * <li> {@code <attribute>=fmtp}
	 * <li> {@code <attribute>=rsaaeskey}
	 * <li> {@code <attribute>=aesiv}
	 * </ul>
	 */
	// private static Pattern s_pattern_sdp_a = Pattern.compile("^([a-z]+):(.*)$");
	// Added min-latency and max-latency tollerence
	private static final Pattern s_pattern_sdp_a = Pattern.compile("^([a-z]+.?[a-z]+):(.*)$");
	/**
	 * SDP {@code a} attribute {@code rtpmap}. Format is <br>
	 * {@code <format> <encoding>} for RAOP/AirTunes instead of {@code <format> <encoding>/<clock rate>}.
	 * <p>
	 * RAOP/AirTunes always uses encoding {@code AppleLossless}
	 */
	private static final Pattern s_pattern_sdp_a_rtpmap = Pattern.compile("^([0-9]+) (.*)$");

	/**
	 * The RTP channel type
	 */
    enum RaopRtpChannelType
	{
		Audio, Control, Timing
	}

    private static final String HeaderTransport = "Transport";
	private static final String HeaderSession = "Session";

	/**
	 * Routes incoming packets from the control and timing channel to the audio channel
	 */
	private class RaopRtpInputToAudioRouterUpstreamHandler extends SimpleChannelUpstreamHandler
	{
		@Override
		public void messageReceived(ChannelHandlerContext ctx, MessageEvent evt) throws Exception
		{
			/* Get audio channel from the enclosing RaopAudioHandler */
			Channel audioChannel;
			synchronized(RaopAudioHandler.this)
			{
				audioChannel = m_audioChannel;
			}

			if((m_audioChannel != null) && m_audioChannel.isOpen() && m_audioChannel.isReadable())
			{
				audioChannel.getPipeline().sendUpstream(new UpstreamMessageEvent(audioChannel, evt.getMessage(), evt.getRemoteAddress()));
			}
		}
	}

	/**
	 * Routes outgoing packets on audio channel to the control or timing channel if appropriate
	 */
	private class RaopRtpAudioToOutputRouterDownstreamHandler extends SimpleChannelDownstreamHandler
	{
		@Override
		public void writeRequested(ChannelHandlerContext ctx, MessageEvent evt) throws Exception
		{
			RaopRtpPacket packet = (RaopRtpPacket) evt.getMessage();

			/* Get control and timing channel from the enclosing RaopAudioHandler */
			Channel controlChannel;
			Channel timingChannel;
			synchronized(RaopAudioHandler.this)
			{
				controlChannel = m_controlChannel;
				timingChannel = m_timingChannel;
			}

			if(packet instanceof RaopRtpPacket.RetransmitRequest)
			{
				if((controlChannel != null) && controlChannel.isOpen() && controlChannel.isWritable())
					controlChannel.write(evt.getMessage());
			}
			else if(packet instanceof RaopRtpPacket.TimingRequest)
			{
				if((timingChannel != null) && timingChannel.isOpen() && timingChannel.isWritable())
					timingChannel.write(evt.getMessage());
			}
			else
			{
				super.writeRequested(ctx, evt);
			}
		}
	}

	/**
	 * Places incoming audio data on the audio output queue
	 */
	public class RaopRtpAudioEnqueueHandler extends SimpleChannelUpstreamHandler
	{
		@Override
		public void messageReceived(ChannelHandlerContext ctx, MessageEvent evt) throws Exception
		{
			if(!(evt.getMessage() instanceof RaopRtpPacket.Audio audioPacket))
			{
				super.messageReceived(ctx, evt);
				return;
			}

            /* Get audio output queue from the enclosing RaopAudioHandler */
			AudioOutputQueue audioOutputQueue;
			synchronized(RaopAudioHandler.this)
			{
				audioOutputQueue = m_audioOutputQueue;
			}

			if(audioOutputQueue != null)
			{
				byte[] samples = new byte[audioPacket.getPayload().capacity()];
				audioPacket.getPayload().getBytes(0, samples);
				m_audioOutputQueue.enqueue(audioPacket.getTimeStamp(), samples);
				if(LOGGER.isTraceEnabled())
                    LOGGER.trace("Packet with sequence {} for playback at {} submitted to audio output queue", audioPacket.getSequence(), audioPacket.getTimeStamp());
			}
			else
			{
				logger.log(Level.WARNING, "No audio queue available, dropping packet");
			}

			super.messageReceived(ctx, evt);
		}
	}

	/**
	 * RSA cipher used to decrypt the AES session key
	 */
	private final Cipher m_rsaPkCS1OaepCipher = AirTunesCrytography.getCipher("RSA/None/OAEPWithSHA1AndMGF1Padding");

	/**
	 * Executor service used for the RTP channels
	 */
	private final ExecutorService m_rtpExecutorService;

	private final ChannelHandler m_exceptionLoggingHandler = new ExceptionLoggingHandler();
	private final ChannelHandler m_decodeHandler = new RaopRtpDecodeHandler();
	private final ChannelHandler m_encodeHandler = new RtpEncodeHandler();
	private final ChannelHandler m_packetLoggingHandler = new RtpLoggingHandler();
	private final ChannelHandler m_inputToAudioRouterDownstreamHandler = new RaopRtpInputToAudioRouterUpstreamHandler();
	private final ChannelHandler m_audioToOutputRouterUpstreamHandler = new RaopRtpAudioToOutputRouterDownstreamHandler();
	private ChannelHandler m_decryptionHandler;
	private ChannelHandler m_audioDecodeHandler;
	private ChannelHandler m_resendRequestHandler;
	private ChannelHandler m_timingHandler;
	private final ChannelHandler m_audioEnqueueHandler = new RaopRtpAudioEnqueueHandler();

	private AudioStreamInformationProvider m_audioStreamInformationProvider;
	private AudioOutputQueue m_audioOutputQueue;

	/**
	 * All RTP channels belonging to this RTSP connection
	 */
	private final ChannelGroup m_rtpChannels = new DefaultChannelGroup();

	private Channel m_audioChannel;
	private Channel m_controlChannel;
	private Channel m_timingChannel;
	private final ExecutionHandler channelExecutionHandler;
	private final IPlayingInformation playingInformation;

	/**
	 * Creates an instance, using the ExecutorService for the RTP channel's datagram socket factory
	 * 
	 * @param rtpExecutorService
	 * @param channelExecutionHandler
	 */
	public RaopAudioHandler(ExecutorService rtpExecutorService, ExecutionHandler channelExecutionHandler, IPlayingInformation playingInformation)
	{
		m_rtpExecutorService = rtpExecutorService;
		this.channelExecutionHandler = channelExecutionHandler;
		this.playingInformation = playingInformation;
		reset();
	}

	/**
	 * Resets stream-related data (i.e. undoes the effect of ANNOUNCE, SETUP and RECORD
	 */
	private void reset()
	{
		if(m_audioOutputQueue != null)
			m_audioOutputQueue.close();

		m_rtpChannels.close();

		m_decryptionHandler = null;
		m_audioDecodeHandler = null;
		m_resendRequestHandler = null;
		m_timingHandler = null;

		m_audioStreamInformationProvider = null;
		m_audioOutputQueue = null;

		m_audioChannel = null;
		m_controlChannel = null;
		m_timingChannel = null;
	}

	@Override
	public void channelClosed(ChannelHandlerContext ctx, ChannelStateEvent evt) throws Exception
	{
		logger.log(Level.INFO, "RTSP connection was shut down, closing RTP channels and audio output queue");

		synchronized(this)
		{
			reset();
		}

		super.channelClosed(ctx, evt);
	}

	@Override
	public void messageReceived(ChannelHandlerContext ctx, MessageEvent evt) throws Exception
	{
		HttpRequest req = (HttpRequest) evt.getMessage();
		HttpMethod method = req.getMethod();

		if(RaopRtspMethods.ANNOUNCE.equals(method))
		{
			announceReceived(ctx, req);
			return;
		}
		else if(RaopRtspMethods.SETUP.equals(method))
		{
			setupReceived(ctx, req);
			return;
		}
		else if(RaopRtspMethods.RECORD.equals(method))
		{
			recordReceived(ctx);
			return;
		}
		else if(RaopRtspMethods.FLUSH.equals(method))
		{
			flushReceived(ctx);
			return;
		}
		else if(RaopRtspMethods.TEARDOWN.equals(method))
		{
			teardownReceived(ctx);
			return;
		}
		else if(RaopRtspMethods.SET_PARAMETER.equals(method))
		{
			setParameterReceived(ctx, req);
			return;
		}
		else if(RaopRtspMethods.GET_PARAMETER.equals(method))
		{
			getParameterReceived(ctx);
			return;
		}

		super.messageReceived(ctx, evt);
	}

	/**
	 * Handles ANNOUNCE requests and creates an {@link AudioOutputQueue} and the following handlers for RTP channels
	 * <ul>
	 * <li>{@link RaopRtpTimingHandler}
	 * <li>{@link RaopRtpRetransmitRequestHandler}
	 * <li>{@link RaopRtpAudioDecryptionHandler}
	 * <li>{@link RaopRtpAudioAlacDecodeHandler}
	 * </ul>
	 */
	public synchronized void announceReceived(ChannelHandlerContext ctx, HttpRequest req) throws Exception
	{
		/* ANNOUNCE must contain stream information in SDP format */
		if(!req.headers().contains(HttpHeaders.CONTENT_TYPE))
			throw new ProtocolException("No Content-Type header");
		if(!"application/sdp".equals(req.headers().get(HttpHeaders.CONTENT_TYPE)))
			throw new ProtocolException("Invalid Content-Type header, expected application/sdp but got " + req.headers().get("Content-Type"));

		reset();

		/* Get SDP stream information */
		String dsp = req.getContent().toString(StandardCharsets.US_ASCII).replace("\r", "");

		SecretKey aesKey = null;
		IvParameterSpec aesIv = null;
		int alacFormatIndex = -1;
		int audioFormatIndex = -1;
		int descriptionFormatIndex = -1;
		String[] formatOptions = null;

		for(String line : dsp.split("\n"))
		{
			/* Split SDP line into attribute and setting */
			Matcher line_matcher = s_pattern_sdp_line.matcher(line);
			if(!line_matcher.matches())
				throw new ProtocolException("Cannot parse SDP line " + line);
			char attribute = line_matcher.group(1).charAt(0);
			String setting = line_matcher.group(2);

			/* Handle attributes */
			switch(attribute)
			{
				case 'm':
					/* Attribute m. Maps an audio format index to a stream */
					Matcher m_matcher = s_pattern_sdp_m.matcher(setting);
					if(!m_matcher.matches())
						throw new ProtocolException("Cannot parse SDP " + attribute + "'s setting " + setting);
					audioFormatIndex = Integer.parseInt(m_matcher.group(2));
					break;

				case 'a':
					/* Attribute a. Defines various session properties */
					Matcher a_matcher = s_pattern_sdp_a.matcher(setting);
					if(!a_matcher.matches())
						throw new ProtocolException("Cannot parse SDP " + attribute + "'s setting " + setting);
					String key = a_matcher.group(1);
					String value = a_matcher.group(2);

                    switch (key) {
                        case "rtpmap" -> {
                            /* Sets the decoder for an audio format index */
                            Matcher a_rtpmap_matcher = s_pattern_sdp_a_rtpmap.matcher(value);
                            if (!a_rtpmap_matcher.matches())
                                throw new ProtocolException("Cannot parse SDP " + attribute + "'s rtpmap entry " + value);

                            int formatIdx = Integer.parseInt(a_rtpmap_matcher.group(1));
                            String format = a_rtpmap_matcher.group(2);
                            if ("AppleLossless".equals(format))
                                alacFormatIndex = formatIdx;
                        }
                        case "fmtp" -> {
                            /* Sets the decoding parameters for a audio format index */
                            String[] parts = value.split(" ");
                            if (parts.length > 0)
                                descriptionFormatIndex = Integer.parseInt(parts[0]);
                            if (parts.length > 1)
                                formatOptions = Arrays.copyOfRange(parts, 1, parts.length);
                        }
                        case "rsaaeskey" -> {
                            /*
                             * Sets the AES key required to decrypt the audio data. The key is encrypted wih the AirTunes private key
                             */
                            byte[] aesKeyRaw;

                            m_rsaPkCS1OaepCipher.init(Cipher.DECRYPT_MODE, AirTunesCrytography.PrivateKey);
                            aesKeyRaw = m_rsaPkCS1OaepCipher.doFinal(Base64.decodeUnpadded(value));

                            aesKey = new SecretKeySpec(aesKeyRaw, "AES");
                        }
                        case "aesiv" ->
                            /* Sets the AES initialization vector */
                                aesIv = new IvParameterSpec(Base64.decodeUnpadded(value));
                        case null, default -> logger.log(Level.INFO, "Key {} was unmapped", key);
                    }
					break;

				default:
					/* Ignore */
					break;
			}
		}

		/* Validate SDP information */

		/* The format index of the stream must match the format index from the rtpmap attribute */
		if(alacFormatIndex != audioFormatIndex)
			throw new ProtocolException("Audio format " + audioFormatIndex + " not supported");

		/* The format index from the rtpmap attribute must match the format index from the fmtp attribute */
		if(audioFormatIndex != descriptionFormatIndex)
			throw new ProtocolException("Auido format " + audioFormatIndex + " lacks fmtp line");

		/* The fmtp attribute must have contained format options */
		if(formatOptions == null)
			throw new ProtocolException("Auido format " + audioFormatIndex + " incomplete, format options not set");

		/* Create decryption handler if an AES key and IV was specified */
		if((aesKey != null) && (aesIv != null))
			m_decryptionHandler = new RaopRtpAudioDecryptionHandler(aesKey, aesIv);

		/* Create an ALAC decoder. The ALAC decoder is our stream information provider */
		RaopRtpAudioAlacDecodeHandler handler = new RaopRtpAudioAlacDecodeHandler(formatOptions);
		m_audioStreamInformationProvider = handler;
		m_audioDecodeHandler = handler;

		/* Create audio output queue with the format information provided by the ALAC decoder */
		m_audioOutputQueue = new AudioOutputQueue(m_audioStreamInformationProvider);

		/* Create timing handle, using the AudioOutputQueue as time source */
		m_timingHandler = new RaopRtpTimingHandler(m_audioOutputQueue);

		/* Create retransmit request handler using the audio output queue as time source */
		m_resendRequestHandler = new RaopRtpRetransmitRequestHandler(m_audioStreamInformationProvider, m_audioOutputQueue);

		HttpResponse response = new DefaultHttpResponse(RtspVersions.RTSP_1_0, RtspResponseStatuses.OK);
		ctx.getChannel().write(response);
	}

	/**
	 * Handles SETUP requests and creates the audio, control and timing RTP channels
	 */
	public synchronized void setupReceived(ChannelHandlerContext ctx, HttpRequest req) throws ProtocolException
	{
		/* Request must contain a Transport header */
		if(!req.headers().contains(HeaderTransport))
			throw new ProtocolException("No Transport header");

		/* Split Transport header into individual options and prepare reponse options list */
		Deque<String> requestOptions = new java.util.LinkedList<>(Arrays.asList(req.headers().get(HeaderTransport).split(";")));
		List<String> responseOptions = new java.util.LinkedList<>();

		/* Transport header. Protocol must be RTP/AVP/UDP */
		String requestProtocol = requestOptions.removeFirst();
		if(!"RTP/AVP/UDP".equals(requestProtocol))
			throw new ProtocolException("Transport protocol must be RTP/AVP/UDP, but was " + requestProtocol);
		responseOptions.add(requestProtocol);

		/* Parse incoming transport options and build response options */
		for(String requestOption : requestOptions)
		{
			/* Split option into key and value */
			Matcher m_transportOption = s_pattern_transportOption.matcher(requestOption);
			if(!m_transportOption.matches())
				throw new ProtocolException("Cannot parse Transport option " + requestOption);
			String key = m_transportOption.group(1);
			String value = m_transportOption.group(3);

            switch (key) {
                case "interleaved" -> {
                    /* Probably means that two channels are interleaved in the stream. Included in the response options */
                    if (!"0-1".equals(value))
                        throw new ProtocolException("Unsupported Transport option, interleaved must be 0-1 but was " + value);
                    responseOptions.add("interleaved=0-1");
                }
                case "mode" -> {
                    /* Means the we're supposed to receive audio data, not send it. Included in the response options */
                    if (!"record".equals(value))
                        throw new ProtocolException("Unsupported Transport option, mode must be record but was " + value);
                    responseOptions.add("mode=record");
                }
                case "control_port" -> {
                    /* Port number of the client's control socket. Response includes port number of *our* control port */
                    int clientControlPort = Integer.parseInt(value);
                    m_controlChannel = createRtpChannel(substitutePort((InetSocketAddress) ctx.getChannel().getLocalAddress(), 0), substitutePort((InetSocketAddress) ctx.getChannel().getRemoteAddress(), clientControlPort), RaopRtpChannelType.Control);
                    logger.log(Level.INFO, "Launched RTP control service on {}", m_controlChannel.getLocalAddress());
                    responseOptions.add("control_port=" + ((InetSocketAddress) m_controlChannel.getLocalAddress()).getPort());
                }
                case "timing_port" -> {
                    /* Port number of the client's timing socket. Response includes port number of *our* timing port */
                    int clientTimingPort = Integer.parseInt(value);
                    m_timingChannel = createRtpChannel(substitutePort((InetSocketAddress) ctx.getChannel().getLocalAddress(), 0), substitutePort((InetSocketAddress) ctx.getChannel().getRemoteAddress(), clientTimingPort), RaopRtpChannelType.Timing);
                    logger.log(Level.INFO, "Launched RTP timing service on {}", m_timingChannel.getLocalAddress());
                    responseOptions.add("timing_port=" + ((InetSocketAddress) m_timingChannel.getLocalAddress()).getPort());
                }
                case null, default ->
                    /* Ignore unknown options */
                        responseOptions.add(requestOption);
            }
		}

		/* Create audio socket and include it's port in our response */
		m_audioChannel = createRtpChannel(substitutePort((InetSocketAddress) ctx.getChannel().getLocalAddress(), 0), null, RaopRtpChannelType.Audio);
        logger.log(Level.INFO, "Launched RTP audio service on {}", m_audioChannel.getLocalAddress());
		responseOptions.add("server_port=" + ((InetSocketAddress) m_audioChannel.getLocalAddress()).getPort());

		/* Build response options string */
		StringBuilder transportResponseBuilder = new StringBuilder();
		for(String responseOption : responseOptions)
		{
			if(!transportResponseBuilder.isEmpty())
				transportResponseBuilder.append(";");
			transportResponseBuilder.append(responseOption);
		}

		/* Send response */
		HttpResponse response = new DefaultHttpResponse(RtspVersions.RTSP_1_0, RtspResponseStatuses.OK);
		response.headers().add(HeaderTransport, transportResponseBuilder.toString());
		response.headers().add(HeaderSession, "DEADBEEEF");
		ctx.getChannel().write(response);
	}

	/**
	 * Handles RECORD request. We did all the work during ANNOUNCE and SETUP, so there's nothing more to do. iTunes reports the initial RTP sequence and playback time here, which would actually be helpful. But iOS doesn't, so we ignore it all together.
	 */
	public synchronized void recordReceived(ChannelHandlerContext ctx) throws Exception
	{
		if(m_audioStreamInformationProvider == null)
			throw new ProtocolException("Audio stream not configured, cannot start recording");

		logger.log(Level.INFO, "Client started streaming");

		HttpResponse response = new DefaultHttpResponse(RtspVersions.RTSP_1_0, RtspResponseStatuses.OK);
		ctx.getChannel().write(response);
	}

	/**
	 * Handle FLUSH requests. iTunes reports the last RTP sequence and playback time here, which would actually be helpful. But iOS doesn't, so we ignore it all together.
	 */
	private synchronized void flushReceived(ChannelHandlerContext ctx)
	{
		if(m_audioOutputQueue != null)
			m_audioOutputQueue.flush();

		logger.log(Level.INFO, "Client paused streaming, flushed audio output queue");

		HttpResponse response = new DefaultHttpResponse(RtspVersions.RTSP_1_0, RtspResponseStatuses.OK);
		ctx.getChannel().write(response);
	}

	/**
	 * Handle TEARDOWN requests.
	 */
	private synchronized void teardownReceived(ChannelHandlerContext ctx)
	{
		HttpResponse response = new DefaultHttpResponse(RtspVersions.RTSP_1_0, RtspResponseStatuses.OK);
		ctx.getChannel().setReadable(false);
		ctx.getChannel().write(response).addListener(future -> {
            future.getChannel().close();
            logger.log(Level.INFO, "RTSP connection closed after client initiated teardown");
        });
	}

	/**
	 * Handle SET_PARAMETER request. Currently only {@code volume} is supported
	 */
	public synchronized void setParameterReceived(ChannelHandlerContext ctx, HttpRequest req) throws ProtocolException
	{
		/* Body in ASCII encoding with unix newlines */

		if(req.headers().get(HttpHeaders.CONTENT_TYPE) != null && req.headers().get(HttpHeaders.CONTENT_TYPE).equalsIgnoreCase("image/jpeg"))
		{
			try
			{
				playingInformation.notify(ImageIO.read(new ByteArrayInputStream(req.getContent().array())));
			}
			catch(IOException e)
			{
				logger.log(Level.DEBUG, e.getMessage(), e);
			}
		}
		else if(req.headers().get(HttpHeaders.CONTENT_TYPE) != null && req.headers().get(HttpHeaders.CONTENT_TYPE).equalsIgnoreCase(Util.APPLICATION_X_DMAP_TAGGED))
		{
			try
			{
				DmapInputStream stream = new DmapInputStream(new ByteArrayInputStream(req.getContent().array()));
				playingInformation.notify((ListingItem)stream.getChunk());
				stream.close();
			}
			catch(IOException e)
			{
				logger.log(Level.ERROR, e.getMessage(), e);
			}
			catch(ProtocolViolationException e)
			{
				logger.log(Level.ERROR, e.getMessage(), e);
			}
		}
		else if(req.headers().get(HttpHeaders.CONTENT_TYPE) != null && req.headers().get(HttpHeaders.CONTENT_TYPE).equalsIgnoreCase("text/parameters"))
		{
			String body = req.getContent().toString(StandardCharsets.US_ASCII).replace("\r", "");

			/* Handle parameters */
			for(String line : body.split("\n"))
			{
				try
				{
					/* Split parameter into name and value */
					Matcher m_parameter = s_pattern_parameter.matcher(line);
					if(!m_parameter.matches())
						throw new ProtocolException("Cannot parse line " + line);

					String name = m_parameter.group(1);
					String value = m_parameter.group(2);

					/* Set output gain */
					if (m_audioOutputQueue != null && "volume".equals(name)) {
						m_audioOutputQueue.setGain(Float.parseFloat(value));
					}

				}
				catch(Throwable e)
				{
					throw new ProtocolException("Unable to parse line " + line);
				}
			}
		}
		else if(req.headers().get(HttpHeaders.CONTENT_TYPE) != null && req.headers().get(HttpHeaders.CONTENT_TYPE).equalsIgnoreCase("image/none"))
		{

		}
		else
		{
            logger.log(Level.WARNING, "Unknown content type: {}", req.headers().get(HttpHeaders.CONTENT_TYPE));
		}
		HttpResponse response = new DefaultHttpResponse(RtspVersions.RTSP_1_0, RtspResponseStatuses.OK);
		ctx.getChannel().write(response);

	}

	/**
	 * Handle GET_PARAMETER request. Currently only {@code volume} is supported
	 */
	public synchronized void getParameterReceived(ChannelHandlerContext ctx)
	{
		StringBuilder body = new StringBuilder();

		if(m_audioOutputQueue != null)
		{
			/* Report output gain */
			body.append("volume: ");
			body.append(m_audioOutputQueue.getGain());
			body.append("\r\n");
		}

		HttpResponse response = new DefaultHttpResponse(RtspVersions.RTSP_1_0, RtspResponseStatuses.OK);
		response.setContent(ChannelBuffers.wrappedBuffer(body.toString().getBytes(StandardCharsets.US_ASCII)));
		ctx.getChannel().write(response);
	}

	/**
	 * Creates an UDP socket and handler pipeline for RTP channels
	 * 
	 * @param local
	 *            local end-point address
	 * @param remote
	 *            remote end-point address
	 * @param channelType
	 *            channel type. Determines which handlers are put into the pipeline
	 * @return open data-gram channel
	 */
	private Channel createRtpChannel(SocketAddress local, SocketAddress remote, RaopRtpChannelType channelType)
	{
		/* Create bootstrap helper for a data-gram socket using NIO */
		ConnectionlessBootstrap bootstrap = new ConnectionlessBootstrap(new NioDatagramChannelFactory(m_rtpExecutorService));

		/*
		 * Set the buffer size predictor to 1500 bytes to ensure that received packets will fit into the buffer. Packets are truncated if they are larger than that!
		 */
		bootstrap.setOption("receiveBufferSizePredictorFactory", new FixedReceiveBufferSizePredictorFactory(1500));

		/* Set the socket's receive buffer size. We set it to 1MB */
		bootstrap.setOption("receiveBufferSize", 1024 * 1024);

		/* Set pipeline factory for the RTP channel */
		bootstrap.setPipelineFactory(() -> {
            ChannelPipeline pipeline = Channels.pipeline();

            pipeline.addLast("executionHandler", channelExecutionHandler);
            pipeline.addLast("exceptionLogger", m_exceptionLoggingHandler);
            pipeline.addLast("decoder", m_decodeHandler);
            pipeline.addLast("encoder", m_encodeHandler);
            /*
             * We pretend that all communication takes place on the audio channel, and simply re-route packets from and to the control and timing channels
             */
            if(!channelType.equals(RaopRtpChannelType.Audio))
            {
                pipeline.addLast("inputToAudioRouter", m_inputToAudioRouterDownstreamHandler);
                /* Must come *after* the router, otherwise incoming packets are logged twice */
                pipeline.addLast("packetLogger", m_packetLoggingHandler);
            }
            else
            {
                /* Must come *before* the router, otherwise outgoing packets are logged twice */
                pipeline.addLast("packetLogger", m_packetLoggingHandler);
                pipeline.addLast("audioToOutputRouter", m_audioToOutputRouterUpstreamHandler);
                pipeline.addLast("timing", m_timingHandler);
                pipeline.addLast("resendRequester", m_resendRequestHandler);
                if(m_decryptionHandler != null)
                    pipeline.addLast("decrypt", m_decryptionHandler);
                if(m_audioDecodeHandler != null)
                    pipeline.addLast("audioDecode", m_audioDecodeHandler);
                pipeline.addLast("enqueue", m_audioEnqueueHandler);
            }

            return pipeline;
        });

		Channel channel = null;
		boolean didThrow = true;
		try
		{
			/* Bind to local address */
			channel = bootstrap.bind(local);

			/* Add to group of RTP channels beloging to this RTSP connection */
			m_rtpChannels.add(channel);

			/* Connect to remote address if one was provided */
			if(remote != null)
				channel.connect(remote);

			didThrow = false;
			return channel;
		}
		finally
		{
			if(didThrow && (channel != null))
				channel.close();
		}
	}

	/**
	 * Modifies the port component of an {@link InetSocketAddress} while leaving the other parts unmodified.
	 * 
	 * @param address
	 *            socket address
	 * @param port
	 *            new port
	 * @return socket address with port substitued
	 */
	private InetSocketAddress substitutePort(InetSocketAddress address, int port)
	{
		/*
		 * The more natural way of doing this would be new InetSocketAddress(address.getAddress(), port), but this leads to a JVM crash on Windows when the new socket address is used to connect() an NIO socket. According to http://stackoverflow.com/questions/1512578/jvm-crash-on-opening-a-return-socketchannel converting to address to a string first fixes the problem.
		 */
		return new InetSocketAddress(address.getAddress().getHostAddress(), port);
	}
}
