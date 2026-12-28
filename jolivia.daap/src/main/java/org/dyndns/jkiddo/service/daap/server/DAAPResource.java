package org.dyndns.jkiddo.service.daap.server;

import java.io.IOException;
import java.lang.System.Logger;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.google.common.base.Strings;
import com.google.common.collect.Iterables;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.dyndns.jkiddo.NotImplementedException;
import org.dyndns.jkiddo.dmap.chunks.audio.AlbumSearchContainer;
import org.dyndns.jkiddo.dmap.chunks.audio.ArtistSearchContainer;
import org.dyndns.jkiddo.dmap.chunks.audio.AudioProtocolVersion;
import org.dyndns.jkiddo.dmap.chunks.audio.DatabaseItems;
import org.dyndns.jkiddo.dmap.chunks.audio.SupportsExtraData;
import org.dyndns.jkiddo.dmap.chunks.audio.SupportsGroups;
import org.dyndns.jkiddo.dmap.chunks.audio.extension.MusicSharingVersion;
import org.dyndns.jkiddo.dmap.chunks.audio.extension.UnknownMQ;
import org.dyndns.jkiddo.dmap.chunks.audio.extension.UnknownSL;
import org.dyndns.jkiddo.dmap.chunks.audio.extension.UnknownSR;
import org.dyndns.jkiddo.dmap.chunks.audio.extension.UnknownTr;
import org.dyndns.jkiddo.dmp.chunks.VersionChunk;
import org.dyndns.jkiddo.dmp.chunks.media.AuthenticationMethod;
import org.dyndns.jkiddo.dmp.chunks.media.AuthenticationMethod.PasswordMethod;
import org.dyndns.jkiddo.dmp.chunks.media.DatabaseCount;
import org.dyndns.jkiddo.dmp.chunks.media.ItemName;
import org.dyndns.jkiddo.dmp.chunks.media.Listing;
import org.dyndns.jkiddo.dmp.chunks.media.LoginRequired;
import org.dyndns.jkiddo.dmp.chunks.media.MediaProtocolVersion;
import org.dyndns.jkiddo.dmp.chunks.media.ReturnedCount;
import org.dyndns.jkiddo.dmp.chunks.media.ServerInfoResponse;
import org.dyndns.jkiddo.dmp.chunks.media.SpecifiedTotalCount;
import org.dyndns.jkiddo.dmp.chunks.media.Status;
import org.dyndns.jkiddo.dmp.chunks.media.SupportsAutoLogout;
import org.dyndns.jkiddo.dmp.chunks.media.SupportsBrowse;
import org.dyndns.jkiddo.dmp.chunks.media.SupportsExtensions;
import org.dyndns.jkiddo.dmp.chunks.media.SupportsIndex;
import org.dyndns.jkiddo.dmp.chunks.media.SupportsPersistentIds;
import org.dyndns.jkiddo.dmp.chunks.media.SupportsPlaylistEdit;
import org.dyndns.jkiddo.dmp.chunks.media.SupportsQuery;
import org.dyndns.jkiddo.dmp.chunks.media.SupportsUpdate;
import org.dyndns.jkiddo.dmp.chunks.media.TimeoutInterval;
import org.dyndns.jkiddo.dmp.chunks.media.UpdateType;
import org.dyndns.jkiddo.dmp.util.DmapUtil;
import org.dyndns.jkiddo.dpap.chunks.picture.PictureProtocolVersion;
import org.dyndns.jkiddo.service.dmap.DMAPResource;
import org.dyndns.jkiddo.service.dmap.IItemManager;
import org.dyndns.jkiddo.service.dmap.Util;
import org.dyndns.jkiddo.zeroconf.IZeroconfManager;


@Consumes(MediaType.WILDCARD)
//@Produces(MediaType.WILDCARD)
public class DAAPResource extends DMAPResource<IItemManager> implements IMusicLibrary {

    private static final Logger logger = System.getLogger(DAAPResource.class.getName());

    public static final String DAAP_PORT_NAME = "DAAP_PORT_NAME";
    public static final String DAAP_RESOURCE = "DAAP_IMPLEMENTATION";

    private static final String MEDIA_KINDS_SHARED_KEY = "Media Kinds Shared";
    private static final String PASSWORD_KEY = "Password";

    private static final VersionChunk pictureProtocolVersion = new PictureProtocolVersion(DmapUtil.PPRO_VERSION_201);
    private static final VersionChunk audioProtocolVersion = new AudioProtocolVersion(DmapUtil.APRO_VERSION_3012);
    private static final VersionChunk mediaProtocolVersion = new MediaProtocolVersion(DmapUtil.MPRO_VERSION_2010);
    private static final MusicSharingVersion musicSharingVersion = new MusicSharingVersion(
            DmapUtil.MUSIC_SHARING_VERSION_3012);

    protected final String serviceGuid;

    @Inject
    public DAAPResource(IZeroconfManager mDNS,
                        @Named(DAAP_PORT_NAME) Integer port,
                        @Named(Util.APPLICATION_NAME) String applicationName,
                        @Named(DAAPResource.DAAP_RESOURCE) IItemManager itemManager) throws IOException {
        super(mDNS, port, itemManager);
        this.name = applicationName;
        this.serviceGuid = Util.toServiceGuid(applicationName);

        this.register();
    }

    @Override
    protected IZeroconfManager.ServiceInfo getServiceInfoToRegister() {
        HashMap<String, String> records = new HashMap<>();
        records.put(MACHINE_NAME_KEY, name);
        records.put("OSsi", "0x15F");

        records.put(MEDIA_KINDS_SHARED_KEY, "1");
        records.put(TXT_VERSION_KEY, TXT_VERSION);
        records.put(MACHINE_ID_KEY, machineId(name));
        records.put(VERSION_KEY, audioProtocolVersion.getValue() + "");
        records.put(ITSH_VERSION_KEY, musicSharingVersion.getValue() + "");
        records.put("MID", mid(name));
        records.put("dmv", mediaProtocolVersion.getValue() + "");
        records.put(DATABASE_ID_KEY, databaseId(name));
        if (PasswordMethod.NO_PASSWORD == itemManager.getAuthenticationMethod()) {
            records.put(PASSWORD_KEY, "0");
            return new IZeroconfManager.ServiceInfo(DAAP_SERVICE_TYPE, name, port, records);
        }
        records.put(PASSWORD_KEY, "1");
        return new IZeroconfManager.ServiceInfo(DAAP_SERVICE_TYPE, name + "_PW", port, records);
    }

    @Override
    @Path("server-info")
    @GET
    public Response serverInfo(@QueryParam("hsgid") String hsgid) throws IOException, SQLException {
        ServerInfoResponse serverInfoResponse = new ServerInfoResponse();

        serverInfoResponse.add(new Status(200));
        serverInfoResponse.add(mediaProtocolVersion);
        serverInfoResponse.add(new ItemName(name));
        serverInfoResponse.add(audioProtocolVersion);
        serverInfoResponse.add(musicSharingVersion);
        serverInfoResponse.add(new SupportsExtraData(7));

        serverInfoResponse.add(new SupportsGroups(SupportsGroups.NO_GROUPS));
        serverInfoResponse.add(new UnknownMQ(true));
        serverInfoResponse.add(new UnknownTr(true));
        serverInfoResponse.add(new UnknownSL(true));
        serverInfoResponse.add(new UnknownSR(true));
        serverInfoResponse.add(new SupportsPlaylistEdit(false));
        serverInfoResponse.add(new LoginRequired(true));
        serverInfoResponse.add(new TimeoutInterval(1800));
        serverInfoResponse.add(new SupportsAutoLogout(true));
        PasswordMethod authenticationMethod = itemManager.getAuthenticationMethod();
        if (authenticationMethod == PasswordMethod.NO_PASSWORD) {
            serverInfoResponse.add(new AuthenticationMethod(AuthenticationMethod.PasswordMethod.NO_PASSWORD));
        } else {
            if (authenticationMethod == PasswordMethod.PASSWORD) {
                serverInfoResponse.add(new AuthenticationMethod(PasswordMethod.PASSWORD));
            } else {
                serverInfoResponse.add(new AuthenticationMethod(PasswordMethod.USERNAME_AND_PASSWORD));
            }

//            serverInfoResponse.add(new
//                    AuthenticationSchemes(AuthenticationSchemes.BASIC_SCHEME |
//                    AuthenticationSchemes.DIGEST_SCHEME));
        }
        serverInfoResponse.add(new SupportsUpdate(true));
        serverInfoResponse.add(new SupportsPersistentIds(true));
        serverInfoResponse.add(new SupportsExtensions(true));
        serverInfoResponse.add(new SupportsBrowse(true));
        serverInfoResponse.add(new SupportsQuery(true));
        serverInfoResponse.add(new SupportsIndex(true));

//        serverInfoResponse.add(new UnknownSE(0x78040061));
//        serverInfoResponse.add(new UnknownCU(0x3F));
//        serverInfoResponse.add(new UnknownFR(0x64));
//        serverInfoResponse.add(new
//                SupportsFairPlay(SupportsFairPlay.UNKNOWN_VALUE));//iTunes 12.3.0.44
//        serverInfoResponse.add(new UnknownSX(0x26f));
//        serverInfoResponse.add(pictureProtocolVersion);
//        final SpeakerMachineList ml = new SpeakerMachineList();
//        ml.add(new MachineAddress(new byte[] {(byte) 0x86, (byte) 0x83, 0x3a, 0x56, (byte) 0xe8, (byte) 0xb8}));
//        ml.add(new MachineAddress(new byte[] {0x40, (byte) 0xf9, (byte) 0xe3, 0x00, 0x00, 0x72}));
//        ml.add(new MachineAddress(new byte[] {0x41, (byte) 0xf9, (byte) 0xe3, 0x00, 0x00, 0x72}));
//        serverInfoResponse.add(ml);
//
//        Util.getHardwareAddress();
//
//        serverInfoResponse.add(new SupportsResolve(true));
        serverInfoResponse.add(new DatabaseCount(itemManager.getDatabases().size()));
//         serverInfoResponse.add(new
//         UTCTime(Calendar.getInstance().getTimeInMillis() / 1000));
//         serverInfoResponse.add(new UTCTimeOffset(7200));

        return Util.buildResponse(serverInfoResponse, getDMAPKey(), name);
    }

    @Override
    @Path("/databases/{databaseId}/items/{itemId}.{format}")
    @GET
    public Response item(@PathParam("databaseId") long databaseId,
                         @PathParam("itemId") long itemId,
                         @PathParam("format") String format,
                         @HeaderParam("Range") String rangeHeader) throws IOException {
        byte[] array = itemManager.getItemAsByteArray(databaseId, itemId);

        long[] range = getRange(rangeHeader, array.length);
        if (range == null) {
            return Response.status(Response.Status.REQUESTED_RANGE_NOT_SATISFIABLE)
                    .header("Content-Range", "bytes */" + array.length)
                    .entity(new byte[0]).type(MediaType.APPLICATION_OCTET_STREAM).build(); // w/o entity, replaced by an error page
        }
        int pos = (int) range[0];
        int end = (int) range[1];

        return Util.buildAudioResponse(Arrays.copyOfRange(array, pos, end), pos, array.length, getDMAPKey(), name);
    }

    private static final Pattern RANGE = Pattern.compile("\\s*bytes\\s*=\\s*(\\d{0,18})\\s*-\\s*(\\d{0,18})\\s*");

    /**
     * an unknown, malformed or multiple range is ignored (the whole is returned), see RFC 9110 14.2.
     *
     * @return {start (inclusive), end (exclusive)}, null when the range is not satisfiable
     */
    static long[] getRange(String rangeHeader, long length) {
        long[] whole = {0, length};
        if (Strings.isNullOrEmpty(rangeHeader)) return whole;
        Matcher matcher = RANGE.matcher(rangeHeader);
        if (!matcher.matches()) return whole;
        String first = matcher.group(1);
        String last = matcher.group(2);
        if (first.isEmpty()) { // the last n bytes
            if (last.isEmpty()) return whole;
            long suffix = Long.parseLong(last);
            return suffix == 0 || length == 0 ? null : new long[] {Math.max(0, length - suffix), length};
        }
        long start = Long.parseLong(first);
        // the last position of the header is inclusive
        long end = last.isEmpty() ? length : Math.min(length, Long.parseLong(last) + 1);
        if (!last.isEmpty() && Long.parseLong(last) < start) return whole;
        return start >= length ? null : new long[] {start, end};
    }

    @Override
    @Path("databases/{databaseId}/items")
    @GET
    public Response items(@PathParam("databaseId") long databaseId,
                          @QueryParam("session-id") long sessionId,
                          @QueryParam("revision-number") long revisionNumber,
                          @QueryParam("delta") long delta,
                          @QueryParam("type") String type,
                          @QueryParam("meta") String meta,
                          @QueryParam("query") String query,
                          @QueryParam("hsgid") String hsgid) throws IOException, SQLException {
        // dpap: limited by query
        // http://192.168.1.2dpap://192.168.1.2:8770/databases/1/items?session-id=1101478641&meta=dpap.thumb,dmap.itemid,dpap.filedata&query=('dmap.itemid:2810','dmap.itemid:2811','dmap.itemid:2812','dmap.itemid:2813','dmap.itemid:2814','dmap.itemid:2815','dmap.itemid:2816','dmap.itemid:2817','dmap.itemid:2818','dmap.itemid:2819','dmap.itemid:2820','dmap.itemid:2821','dmap.itemid:2822','dmap.itemid:2823','dmap.itemid:2824','dmap.itemid:2825','dmap.itemid:2826','dmap.itemid:2827','dmap.itemid:2851','dmap.itemid:2852')

        // GET
        // dpap://192.168.1.2:8770/databases/1/items?session-id=1101478641&meta=dpap.hires,dmap.itemid,dpap.filedata&query=('dmap.itemid:2742')
        // HTTP/1.1

        // .getDatabases(), new Predicate<Database>() {
        //     @Override public boolean apply(Database database) {
        //         return database.getItemId() == databaseId;
        //     }
        // }).getItems();
        Iterable<String> parameters = DmapUtil.parseMeta(meta);

        DatabaseItems databaseSongs = new DatabaseItems();
        databaseSongs.add(new Status(200));
        databaseSongs.add(new UpdateType(0));

        Listing listing = itemManager.getMediaItems(databaseId, parameters);
        databaseSongs.add(new SpecifiedTotalCount(Iterables.size(listing.getListingItems())));
        databaseSongs.add(new ReturnedCount(Iterables.size(listing.getListingItems())));

//        for (MediaItem item : items) {
//            ListingItem listingItem = new
//                    ListingItem();
//            if ("all".equals(meta)) {
//                listingItem.add(item.getChunk("dmap.itemkind"));
//                for (Chunk chunk :
//                        item.getChunks()) {
//                    if (chunk.getName().equals("dmap.itemkind"))
//                        continue;
//                    listingItem.add(chunk);
//                }
//            } else {
//                for (String key :
//                        parameters) {
//                    Chunk chunk = item.getChunk(key);
//                    if (chunk != null) {
//                        listingItem.add(chunk);
//                    } else {
//                        logger.log(Level.INFO, "Unknown chunk type: " +
//                                key);
//                    }
//                }
//            }
//            listing.add(listingItem);
//        }

        databaseSongs.add(listing);

//        if (request.isUpdateType() && deletedSongs != null) {
//            DeletedIdListing deletedListing = new DeletedIdListing();
//
//            for (Song song : deletedSongs) {
//                deletedListing.add(song.getChunk("dmap.itemid"));
//            }
//
//            databaseSongs.add(deletedListing);
//        }

        return Util.buildResponse(databaseSongs, getDMAPKey(), name);
    }

    @Override
    // @Path("databases/{databaseId}/groups/{groupdId}/extra_data/artwork")
    @Path("databases/{databaseId}/items/{groupdId}/extra_data/artwork")
    @GET
    public Response artwork(@PathParam("databaseId") long databaseId,
                            @PathParam("groupId") long groupId,
                            @QueryParam("session-id") long sessionId,
                            @QueryParam("mw") String mw,
                            @QueryParam("mh") String mh,
                            @QueryParam("group-type") String group_type,
                            @QueryParam("daapSecInfo") String daapSecInfo) throws IOException {
        throw new NotImplementedException();
    }

    @Override
    @Path("databases/{databaseId}/groups")
    @GET
    public Response groups(@PathParam("databaseId") long databaseId,
                           @QueryParam("meta") String meta,
                           @QueryParam("type") String type,
                           @QueryParam("group-type") String groupType,
                           @QueryParam("sort") String sort,
                           @QueryParam("include-sort-headers") long includeSortHeaders,
                           @QueryParam("query") String query,
                           @QueryParam("session-id") long sessionId,
                           @QueryParam("hsgid") String hsgid) throws IOException, SQLException {
        Iterable<String> parameters = DmapUtil.parseMeta(meta);
        if ("artists".equalsIgnoreCase(groupType)) {
            ArtistSearchContainer response = new ArtistSearchContainer();
            response.add(new Status(200));
            response.add(new UpdateType(0));
            //response.add(new SpecifiedTotalCount(0)); //
            //response.add(new ReturnedCount(0)); //

            //Listing listing = new Listing();
            Listing listing = itemManager.getMediaItems(databaseId, parameters);
            response.add(new SpecifiedTotalCount(Iterables.size(listing.getListingItems())));
            response.add(new ReturnedCount(Iterables.size(listing.getListingItems())));
            //listing.add(new SortingHeaderListing()); //
            response.add(listing);

            return Util.buildResponse(response, getDMAPKey(), name);
        } else if ("albums".equalsIgnoreCase(groupType)) {
            AlbumSearchContainer response = new AlbumSearchContainer();
            response.add(new Status(200));
            response.add(new UpdateType(0));

            Listing listing = itemManager.getMediaItems(databaseId, parameters);
            response.add(new SpecifiedTotalCount(Iterables.size(listing.getListingItems())));
            response.add(new ReturnedCount(Iterables.size(listing.getListingItems())));

            //Listing listing = new Listing();
            response.add(listing);

            return Util.buildResponse(response, getDMAPKey(), name);
        } else
            throw new NotImplementedException();
    }

    @Override
    public String getDMAPKey() {
        return "DAAP-Server";
    }
}
