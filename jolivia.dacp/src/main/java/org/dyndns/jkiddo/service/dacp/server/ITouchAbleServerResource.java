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

package org.dyndns.jkiddo.service.dacp.server;

import java.io.IOException;
import java.io.InputStream;
import java.sql.SQLException;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;


public interface ITouchAbleServerResource {

    String DACP_TYPE = "_dacp._tcp.local.";
    /**
     * Service running when the iTunes instance is already paired with some remotes.
     */
    String TOUCH_ABLE_SERVER = "_touch-able._tcp.local.";

    @GET
    @Path("server-info")
    Response serverInfo(@QueryParam("hsgid") String hsgid) throws IOException, SQLException;

    @GET
    @Path("login")
    Response login(@QueryParam("pairing-guid") String guid,
                   @QueryParam("hasFP") int value,
                   @QueryParam("hsgid") String hsgid) throws IOException;

    @Path("update")
    @GET
    Response update(@QueryParam("session-id") long sessionId,
                    @QueryParam("revision-number") long revisionNumber,
                    @QueryParam("delta") long delta,
                    @QueryParam("daap-no-disconnect") int daapNoDisconnect,
                    @QueryParam("hsgid") String hsgid) throws IOException;

    @GET
    @Path("logout")
    Response logout(@QueryParam("session-id") long session_id);

    @GET
    @Path("fp-setup")
    Response fpSetup(@QueryParam("session-id") long session_id,
                     @QueryParam("hsgid") String hsgid,
                     InputStream inputStream) throws IOException;

    @GET
    @Path("home-share-verify")
    Response homeShareVerify(@QueryParam("session-id") long session_id,
                             @QueryParam("hsgid") String hsgid,
                             @QueryParam("hspid") String hspid);

    @Path("databases")
    @GET
    Response databases(@QueryParam("session-id") long sessionId,
                       @QueryParam("revision-number") long revisionNumber,
                       @QueryParam("delta") long delta,
                       @QueryParam("hsgid") String hsgid) throws IOException, SQLException;

    @Path("databases/{databaseId}/edit")
    @GET
    Response editPlaylist(@PathParam("databaseId") long databaseId,
                          @QueryParam("session-id") long sessionId,
                          @QueryParam("action") String action,
                          @QueryParam("edit-params") String edit_params) throws IOException;

    @Path("databases/{databaseId}/containers")
    @GET
    Response containers(@PathParam("databaseId") long databaseId,
                        @QueryParam("session-id") long sessionId,
                        @QueryParam("revision-number") long revisionNumber,
                        @QueryParam("delta") long delta,
                        @QueryParam("meta") String meta,
                        @QueryParam("hsgid") String hsgid) throws IOException, SQLException;

    @Path("databases/{databaseId}/groups")
    @GET
    Response groups(@PathParam("databaseId") long databaseId,
                    @QueryParam("meta") String meta,
                    @QueryParam("type") String type,
                    @QueryParam("group-type") String groupType,
                    @QueryParam("sort") String sort,
                    @QueryParam("include-sort-headers") long includeSortHeaders,
                    @QueryParam("query") String query,
                    @QueryParam("session-id") long sessionId,
                    @QueryParam("hsgid") String hsgid) throws IOException, SQLException;

    @Path("databases/{databaseId}/containers/{containerId}/items")
    @GET
    Response containerItems(@PathParam("containerId") long containerId,
                            @PathParam("databaseId") long databaseId,
                            @QueryParam("session-id") long sessionId,
                            @QueryParam("revision-number") long revisionNumber,
                            @QueryParam("delta") long delta,
                            @QueryParam("meta") String meta,
                            @QueryParam("type") String type,
                            @QueryParam("group-type") String group_type,
                            @QueryParam("sort") String sort,
                            @QueryParam("include-sort-headers") String include_sort_headers,
                            @QueryParam("query") String query,
                            @QueryParam("index") String index,
                            @QueryParam("hsgid") String hsgid) throws IOException, SQLException;

    @Path("databases/{databaseId}/groups/{groupdId}/extra_data/artwork")
    @GET
    Response artwork(@PathParam("databaseId") long databaseId,
                     @QueryParam("mw") String mw,
                     @QueryParam("mh") String mh,
                     @QueryParam("session-id") long sessionId,
                     @QueryParam("group-type") String groupType,
                     @QueryParam("hsgid") String hsgid);

    @Path("databases/{databaseId}/browse/artists")
    @GET
    Response artists(@PathParam("databaseId") long databaseId,
                     @QueryParam("session-id") long sessionId,
                     @QueryParam("include-sort-headers") long includeSortHeaders,
                     @QueryParam("filter") String filter);

    @GET
    @Path("ctrl-int")
    Response ctrlInt(@Context HttpServletRequest httpServletRequest,
                     @Context HttpServletResponse httpServletResponse,
                     @QueryParam("hsgid") String hsgid) throws IOException;

    @GET
    @Path("ctrl-int/1/pause")
    Response pause(@QueryParam("session-id") long session_id);

    @GET
    @Path("ctrl-int/1/stop")
    Response stop(@QueryParam("session-id") long session_id);

    @GET
    @Path("ctrl-int/1/playpause")
    Response playpause(@QueryParam("session-id") long session_id);

    @GET
    @Path("ctrl-int/1/nextitem")
    Response nextitem(@QueryParam("session-id") long session_id);

    @GET
    @Path("ctrl-int/1/previtem")
    Response previtem(@QueryParam("session-id") long session_id);

    @GET
    @Path("ctrl-int/1/playlist")
    Response playlist(@QueryParam("session-id") long session_id);

    @GET
    @Path("ctrl-int/1/setproperty")
    Response setproperty(@Context UriInfo uriInfo,
                         @QueryParam("dmcp.volume") String dmcpVolume,
                         @QueryParam("dacp.playingtime") String dacpPlayingtime,
                         @QueryParam("dacp.shufflestate") String dacpShufflestate,
                         @QueryParam("dacp.repeatstate") String dacpRepeatstate,
                         @QueryParam("session-id") long session_id);

    @GET
    @Path("ctrl-int/1/getproperty")
    Response getproperty(@Context UriInfo uriInfo,
                         @QueryParam("properties") String properties,
                         @QueryParam("session-id") long session_id,
                         @QueryParam("hsgid") String hsgid) throws IOException;

    @GET
    @Path("ctrl-int/1/playstatusupdate")
    Response playstatusupdate(@QueryParam("revision-number") long revisionNumber,
                              @QueryParam("session-id") long session_id,
                              @QueryParam("hsgid") String hsgid) throws IOException;

    @GET
    @Path("ctrl-int/1/cue")
    Response cue(@QueryParam("commmand") String command,
                 @QueryParam("query") String query,
                 @QueryParam("index") String index,
                 @QueryParam("sort") String sort,
                 @QueryParam("session-id") long session_id);

    @GET
    @Path("ctrl-int/1/getspeakers")
    Response getspeakers(@QueryParam("session-id") long session_id,
                         @QueryParam("hsgid") String hsgid) throws IOException;

    @GET
    @Path("ctrl-int/1/setspeakers")
    Response setspeakers(@QueryParam("speaker-id") String speaker_id,
                         @QueryParam("session-id") long session_id);

    @GET
    @Path("ctrl-int/1/playspec")
    Response playspec(@QueryParam("container-item-spec") String container_item_spec,
                      @QueryParam("item-spec") String item_spec,
                      @QueryParam("container-spec") String container_spec,
                      @QueryParam("dacp.shufflestate") String dacp_shufflestate,
                      @QueryParam("database-spec") String database_spec,
                      @QueryParam("playlist-spec") String playlist_spec,
                      @QueryParam("session-id") long session_id);

    @GET
    @Path("ctrl-int/1/playqueue-contents")
    Response playQueueContents(@QueryParam("span") int span,
                               @QueryParam("session-id") long session_id);

    @GET
    @Path("ctrl-int/1/nowplayingartwork")
    Response nowplayingartwork(@QueryParam("mw") String mw,
                               @QueryParam("mh") String mh,
                               @QueryParam("session-id") long session_id,
                               @QueryParam("hsgid") String hsgid);

    @GET
    @Path("ctrl-int/1/set-genius-seed")
    Response editGenius(@QueryParam("database-spec") String database_spec,
                        @QueryParam("item-spec") String item_spec,
                        @QueryParam("session-id") long session_id);

    @Path("ctrl-int/1/playqueue-edit")
    @GET
    Response playQueueEdit(@Context HttpServletRequest httpServletRequest,
                           @Context HttpServletResponse httpServletResponse,
                           @QueryParam("commmand") String command,
                           @QueryParam("query") String query,
                           @QueryParam("queuefilter") String index,
                           @QueryParam("sort") String sort,
                           @QueryParam("session-id") long session_id) throws Exception;
}
