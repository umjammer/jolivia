/*
 * Copyright (c) 2013 Jens Kristian Villadsen.
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the GNU Public License v3.0
 * which accompanies this distribution, and is available at
 * http://www.gnu.org/licenses/gpl.html
 *
 * Contributors:
 *     Jens Kristian Villadsen - Lead developer, owner and creator
 */

package org.dyndns.jkiddo.service.dacp.client;

import java.io.IOException;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.Response;


public interface ITouchRemoteResource {

    String TOUCH_REMOTE_CLIENT = "_touch-remote._tcp.local.";

    @GET
    @Path("pair")
    Response pair(@Context HttpServletRequest httpServletRequest,
                  @Context HttpServletResponse httpServletResponse,
                  @QueryParam("pairingcode") String pairingcode,
                  @QueryParam("servicename") String servicename) throws IOException;
}
