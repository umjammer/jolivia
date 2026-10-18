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

import java.nio.charset.Charset;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

import org.jboss.netty.channel.ChannelHandlerContext;
import org.jboss.netty.channel.ChannelStateEvent;
import org.jboss.netty.channel.MessageEvent;
import org.jboss.netty.channel.SimpleChannelHandler;
import org.jboss.netty.handler.codec.http.HttpRequest;
import org.jboss.netty.handler.codec.http.HttpResponse;

/**
 * Logs RTSP requests and responses.
 */
public class RtspLoggingHandler extends SimpleChannelHandler
{
	private static final Logger LOGGER = Logger.getLogger(RtspLoggingHandler.class.getName());

	@Override
	public void channelConnected(ChannelHandlerContext ctx, ChannelStateEvent e) throws Exception
	{
		logger.log(Level.INFO, "Client " + e.getChannel().getRemoteAddress() + " connected on " + e.getChannel().getLocalAddress());
	}

	@Override
	public void messageReceived(ChannelHandlerContext ctx, MessageEvent evt) throws Exception
	{
		try
		{
			HttpRequest req = (HttpRequest) evt.getMessage();

			Level level = Level.FINE;
			if(LOGGER.isLoggable(level))
			{
				String content = req.getContent().toString(Charset.defaultCharset());

				StringBuilder s = new StringBuilder();
				s.append(">");
				s.append(req.getMethod());
				s.append(" ");
				s.append(req.getUri());
				s.append("\n");
				for(Map.Entry<String, String> header : req.headers())
				{
					s.append("  ");
					s.append(header.getKey());
					s.append(": ");
					s.append(header.getValue());
					s.append("\n");
				}
				s.append(content);
				LOGGER.log(Level.FINE, s.toString());
			}
		}
		catch(Exception e)
		{
			logger.log(Level.ERROR, e.getMessage(), e);
		}

		super.messageReceived(ctx, evt);
	}

	@Override
	public void writeRequested(ChannelHandlerContext ctx, MessageEvent evt) throws Exception
	{
		HttpResponse resp = (HttpResponse) evt.getMessage();

		Level level = Level.FINE;
		if(LOGGER.isLoggable(level))
		{
			StringBuilder s = new StringBuilder();
			s.append("<");
			s.append(resp.getStatus().getCode());
			s.append(" ");
			s.append(resp.getStatus().getReasonPhrase());
			s.append("\n");
			for(Map.Entry<String, String> header : resp.headers())
			{
				s.append("  ");
				s.append(header.getKey());
				s.append(": ");
				s.append(header.getValue());
				s.append("\n");
			}
			LOGGER.log(Level.FINE, s.toString());
		}

		super.writeRequested(ctx, evt);
	}
}
