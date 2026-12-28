package org.dyndns.jkiddo.logic.desk;

import java.io.IOException;
import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.dyndns.jkiddo.dmap.chunks.audio.AlbumArtist;
import org.dyndns.jkiddo.dmap.chunks.audio.SongAlbum;
import org.dyndns.jkiddo.dmap.chunks.audio.SongAlbumId;
import org.dyndns.jkiddo.dmap.chunks.audio.SongArtist;
import org.dyndns.jkiddo.dmap.chunks.audio.SongArtistId;
import org.dyndns.jkiddo.dmap.chunks.audio.SongArtworkCount;
import org.dyndns.jkiddo.dmap.chunks.audio.SongBitrate;
import org.dyndns.jkiddo.dmap.chunks.audio.SongCodecType;
import org.dyndns.jkiddo.dmap.chunks.audio.SongDataKind;
import org.dyndns.jkiddo.dmap.chunks.audio.SongDateAdded;
import org.dyndns.jkiddo.dmap.chunks.audio.SongDateModified;
import org.dyndns.jkiddo.dmap.chunks.audio.SongDescription;
import org.dyndns.jkiddo.dmap.chunks.audio.SongExtraData;
import org.dyndns.jkiddo.dmap.chunks.audio.SongFormat;
import org.dyndns.jkiddo.dmap.chunks.audio.SongGenre;
import org.dyndns.jkiddo.dmap.chunks.audio.SongSampleRate;
import org.dyndns.jkiddo.dmap.chunks.audio.SongSize;
import org.dyndns.jkiddo.dmap.chunks.audio.SongTime;
import org.dyndns.jkiddo.dmap.chunks.audio.SortAlbum;
import org.dyndns.jkiddo.dmap.chunks.audio.SortAlbumArtist;
import org.dyndns.jkiddo.dmap.chunks.audio.SortArtist;
import org.dyndns.jkiddo.dmap.chunks.audio.SortName;
import org.dyndns.jkiddo.dmap.chunks.audio.extension.ExtendedMediaKind;
import org.dyndns.jkiddo.dmap.chunks.audio.extension.MediaKind;
import org.dyndns.jkiddo.dmp.chunks.media.ContainerItemId;
import org.dyndns.jkiddo.dmp.chunks.media.ItemId;
import org.dyndns.jkiddo.dmp.chunks.media.ItemKind;
import org.dyndns.jkiddo.dmp.chunks.media.ItemName;
import org.dyndns.jkiddo.dmp.chunks.media.Listing;
import org.dyndns.jkiddo.dmp.chunks.media.ListingItem;
import org.dyndns.jkiddo.dmp.chunks.media.PersistentId;
import org.dyndns.jkiddo.dmp.model.MediaItem;
import org.dyndns.jkiddo.logic.interfaces.IMusicStoreReader;
import org.json.JSONArray;
import org.json.JSONObject;
import vavi.net.auth.cookie.Cookie;
import vavi.net.auth.cookie.chrome.mac.MacChromeCookie;


/**
 * YouTube Music uploaded songs reader.
 * <p>
 * a java port of the parts of <a href="https://github.com/sigma67/ytmusicapi">ytmusicapi</a>
 * which are needed to list the songs uploaded to YouTube Music (formerly Google Play Music).
 * authentication is done by the cookies of the Chrome browser logged in to music.youtube.com.
 * <p>
 * the stream url of a song needs yt-dlp and deno to be installed, see {@link YouTubePlayerCipher}.
 * <p>
 * system properties, the server can't filter by regex, but with these only the songs of the matching artists
 * or albums are requested instead of the whole library. a regex matches any part of a name.
 * <ul>
 *  <li>{@code ytmusic.artist} ... regex for artist names, default is all</li>
 *  <li>{@code ytmusic.album} ... regex for album titles, default is all. when both are set, both must match</li>
 * </ul>
 */
public class YouTubeMusicStoreReader implements IMusicStoreReader {

    private static final Logger logger = System.getLogger(YouTubeMusicStoreReader.class.getName());

    private static final String ORIGIN = "https://music.youtube.com";
    private static final String BASE_URL = ORIGIN + "/youtubei/v1/";
    private static final String USER_AGENT = "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0.0.0 Safari/537.36";
    private static final String UPLOADED_SONGS = "FEmusic_library_privately_owned_tracks";
    private static final String UPLOADED_ARTISTS = "FEmusic_library_privately_owned_artists";
    private static final String UPLOADED_ALBUMS = "FEmusic_library_privately_owned_releases";

    /** uploaded song */
    record Song(String entityId, String videoId, String title, String artist, String album, long durationMillis) {}

    private final HttpClient client = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).build();
    private final YouTubePlayerCipher cipher = new YouTubePlayerCipher(client, ORIGIN, USER_AGENT);
    private final Cookie cookieProvider;
    /** null for all */
    private final Pattern artistFilter = patternProperty("ytmusic.artist");
    /** null for all */
    private final Pattern albumFilter = patternProperty("ytmusic.album");

    private record Session(String cookie, String sapisid) {}

    /** google rotates the cookies, so this gets old while running */
    private volatile Session session;
    /** loaded in background, it takes minutes for a large library */
    private final CompletableFuture<List<Song>> songs;

    /** uses the cookies of the default profile of Chrome */
    public YouTubeMusicStoreReader() throws IOException {
        this(new MacChromeCookie());
    }

    public YouTubeMusicStoreReader(Cookie cookieProvider) throws IOException {
        this.cookieProvider = cookieProvider;
        this.session = readSession();

        logger.log(Level.INFO, "YTM: start");
        songs = CompletableFuture.supplyAsync(() -> {
            try {
                List<Song> loaded = getLibraryUploadSongs();
                logger.log(Level.INFO, "YTM: done: " + loaded.size());
                return loaded;
            } catch (IOException e) {
                throw new CompletionException(e);
            }
        }, task -> {
            Thread thread = new Thread(task, "YTM-loader");
            thread.setDaemon(true);
            thread.start();
        });
    }

    /** @return null when the property is not set */
    private static Pattern patternProperty(String key) {
        String regex = System.getProperty(key);
        return regex == null || regex.isEmpty() ? null : Pattern.compile(regex);
    }

    /** reads the current cookies of the browser */
    private Session readSession() throws IOException {
        Map<String, String> cookies = cookieProvider.getCookie("youtube.com");
        cookies.replaceAll((k, v) -> stripDomainHash(v));
        String cookie = cookies.entrySet().stream()
                .filter(e -> e.getValue() != null)
                .map(e -> e.getKey() + "=" + e.getValue())
                .collect(Collectors.joining("; "));
        String sapisid = cookies.get("__Secure-3PAPISID");
        if (sapisid == null) sapisid = cookies.get("SAPISID");
        if (sapisid == null) {
            throw new IllegalStateException("no SAPISID cookie, log in to " + ORIGIN + " by Chrome first");
        }
        return new Session(cookie, sapisid);
    }

    /**
     * since chrome cookie db version 24, a decrypted value is prefixed by 32 bytes sha256 of the host key.
     * vavi-net-auth-common 0.1.16 doesn't strip it (decoded as us-ascii, so 32 chars).
     */
    static String stripDomainHash(String value) {
        if (value == null || value.length() < 32) return value;
        boolean binary = value.substring(0, 32).chars().anyMatch(c -> c < 0x20 || c > 0x7e);
        return binary ? value.substring(32) : value;
    }

    @Override
    public String getName() {
        return "YouTube Music Library";
    }

    /** @return uploaded songs, waits until all of them are loaded */
    public List<Song> getSongs() {
        return songs.join();
    }

    /** ytmusicapi helpers.get_authorization */
    private static String getAuthorization(String sapisid) {
        try {
            String ts = String.valueOf(System.currentTimeMillis() / 1000);
            MessageDigest sha1 = MessageDigest.getInstance("SHA-1");
            byte[] hash = sha1.digest((ts + " " + sapisid + " " + ORIGIN).getBytes(StandardCharsets.UTF_8));
            return "SAPISIDHASH " + ts + "_" + HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** ytmusicapi helpers.initialize_context */
    private static JSONObject context() {
        String version = "1." + LocalDate.now(ZoneOffset.UTC).format(DateTimeFormatter.BASIC_ISO_DATE) + ".01.00";
        return new JSONObject()
                .put("client", new JSONObject()
                        .put("clientName", "WEB_REMIX")
                        .put("clientVersion", version)
                        .put("hl", "en"))
                .put("user", new JSONObject());
    }

    /** ytmusicapi YTMusic._send_request */
    private JSONObject sendRequest(String endpoint, JSONObject body, String additionalParams) throws IOException {
        Session session = this.session;
        body.put("context", context());
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + endpoint + "?alt=json" + additionalParams))
                .header("user-agent", USER_AGENT)
                .header("accept", "*/*")
                .header("content-type", "application/json")
                .header("origin", ORIGIN)
                .header("x-origin", ORIGIN)
                .header("x-goog-authuser", "0")
                .header("authorization", getAuthorization(session.sapisid()))
                .header("cookie", session.cookie())
                .POST(HttpRequest.BodyPublishers.ofString(body.toString()))
                .build();
        try {
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                throw new IOException("server returned " + response.statusCode() + ": " + response.body());
            }
            return new JSONObject(response.body());
        } catch (InterruptedException e) {
            throw new IOException(e);
        }
    }

    /** @return uploaded songs, limited by the filters */
    private List<Song> getLibraryUploadSongs() throws IOException {
        List<Song> songs = new ArrayList<>();
        if (artistFilter == null && albumFilter == null) {
            browseAll(UPLOADED_SONGS, items -> {
                parseUploadedItems(items, songs);
                logger.log(Level.DEBUG, "YTM: " + songs.size());
            });
            return songs;
        }

        // the lists of artists and albums are much shorter than the one of songs
        Map<String, String> browseIds = new LinkedHashMap<>();
        if (artistFilter != null) {
            browseAll(UPLOADED_ARTISTS, items -> browseIds.putAll(matchingBrowseIds(items, artistFilter)));
        } else {
            browseAll(UPLOADED_ALBUMS, items -> browseIds.putAll(matchingBrowseIds(items, albumFilter)));
        }
        logger.log(Level.INFO, "YTM: matching " + (artistFilter != null ? "artists: " : "albums: ") + browseIds.size());
        for (Map.Entry<String, String> entry : browseIds.entrySet()) {
            List<Song> found = new ArrayList<>();
            browseAll(entry.getKey(), items -> parseUploadedItems(items, found));
            found.forEach(song -> songs.add(withArtist(song, entry.getValue())));
            logger.log(Level.DEBUG, "YTM: " + songs.size());
        }
        return filterSongs(songs, artistFilter != null ? albumFilter : null);
    }

    /** a song by several artists is listed for each of them, so duplicates are removed also */
    static List<Song> filterSongs(List<Song> songs, Pattern album) {
        Map<String, Song> unique = new LinkedHashMap<>();
        for (Song song : songs) {
            if (album == null || album.matcher(song.album()).find()) unique.putIfAbsent(song.videoId(), song);
        }
        return new ArrayList<>(unique.values());
    }

    /** an album page may omit the artists of songs, the album artist is the best substitute (might differ from the real one) */
    static Song withArtist(Song song, String artist) {
        return !song.artist().isEmpty() ? song :
                new Song(song.entityId(), song.videoId(), song.title(), artist, song.album(), song.durationMillis());
    }

    /**
     * @param items artists (list) or albums (grid)
     * @return browse id to album artist (empty for artists or when unknown)
     */
    static Map<String, String> matchingBrowseIds(JSONArray items, Pattern name) {
        Map<String, String> browseIds = new LinkedHashMap<>();
        for (int i = 0; i < items.length(); i++) {
            JSONObject item = items.getJSONObject(i);
            JSONObject data;
            String text;
            if (item.has("musicResponsiveListItemRenderer")) {
                data = item.getJSONObject("musicResponsiveListItemRenderer");
                text = columnText(data.optJSONArray("flexColumns", new JSONArray()), 0, false);
            } else if (item.has("musicTwoRowItemRenderer")) {
                data = item.getJSONObject("musicTwoRowItemRenderer");
                text = findString(data.optJSONObject("title"), "text");
            } else {
                continue;
            }
            String browseId = findString(data.optJSONObject("navigationEndpoint"), "browseId");
            if (browseId != null && text != null && name.matcher(text).find()) browseIds.put(browseId, albumArtist(data));
        }
        return browseIds;
    }

    /** the subtitle is like "Album • artist • year", only artists have a link */
    private static String albumArtist(JSONObject data) {
        JSONArray runs = data.optJSONObject("subtitle", new JSONObject()).optJSONArray("runs", new JSONArray());
        List<String> artists = new ArrayList<>();
        for (int i = 0; i < runs.length(); i++) {
            JSONObject run = runs.getJSONObject(i);
            if (run.has("navigationEndpoint")) artists.add(run.optString("text", ""));
        }
        return String.join(", ", artists);
    }

    /**
     * ytmusicapi uploads.get_library_upload_* (limit = None)
     * @param consumer receives the items of each page
     */
    private void browseAll(String browseId, Consumer<JSONArray> consumer) throws IOException {
        JSONObject response = sendRequest("browse", new JSONObject().put("browseId", browseId), "");
        JSONObject shelf = findObjectByKey(response, "musicShelfRenderer");
        if (shelf == null) shelf = findObjectByKey(response, "gridRenderer");
        if (shelf == null) {
            logger.log(Level.WARNING, "no uploaded items: " + browseId);
            return;
        }

        while (shelf != null) {
            JSONArray items = shelf.optJSONArray("contents"); // shelf
            if (items == null) items = shelf.optJSONArray("items"); // grid
            if (items != null) consumer.accept(items);

            if (shelf.has("continuations")) { // old style
                String token = shelf.getJSONArray("continuations").getJSONObject(0)
                        .getJSONObject("nextContinuationData").getString("continuation");
                String params = "&ctoken=" + token + "&continuation=" + token + "&type=next";
                response = sendRequest("browse", new JSONObject().put("browseId", browseId), params);
                JSONObject contents = response.optJSONObject("continuationContents", new JSONObject());
                shelf = contents.optJSONObject("musicShelfContinuation");
                if (shelf == null) shelf = contents.optJSONObject("gridContinuation");
            } else { // new style, the last item of contents is a continuation
                String token = continuationToken(items);
                if (token == null) break;
                response = sendRequest("browse", new JSONObject().put("continuation", token), "");
                JSONObject action = findObjectByKey(response, "appendContinuationItemsAction");
                items = action != null ? action.optJSONArray("continuationItems") : null;
                shelf = items != null ? new JSONObject().put("contents", items) : null;
            }
        }
    }

    private static String continuationToken(JSONArray contents) {
        if (contents == null || contents.isEmpty()) return null;
        JSONObject last = contents.getJSONObject(contents.length() - 1).optJSONObject("continuationItemRenderer");
        if (last == null) return null;
        return last.optJSONObject("continuationEndpoint", new JSONObject())
                .optJSONObject("continuationCommand", new JSONObject())
                .optString("token", null);
    }

    /** ytmusicapi parsers.uploads.parse_uploaded_items */
    private static void parseUploadedItems(JSONArray results, List<Song> songs) {
        if (results == null) return;
        for (int i = 0; i < results.length(); i++) {
            JSONObject data = results.getJSONObject(i).optJSONObject("musicResponsiveListItemRenderer");
            // the "shuffle all" item and continuations have no menu
            if (data == null || !data.has("menu")) continue;
            try {
                JSONArray menuItems = data.getJSONObject("menu").getJSONObject("menuRenderer").getJSONArray("items");
                String videoId = findString(data.optJSONObject("playlistItemData"), "videoId");
                if (videoId == null) videoId = findString(menuItems, "videoId");
                if (videoId == null) continue;
                String entityId = findString(menuItems, "entityId");
                JSONArray columns = data.getJSONArray("flexColumns");
                String title = columnText(columns, 0, false);
                String artist = columnText(columns, 1, true);
                String album = columnText(columns, 2, false);
                long duration = 0;
                if (data.has("fixedColumns")) {
                    duration = parseDuration(columnText(data.getJSONArray("fixedColumns"), 0, false));
                }
                songs.add(new Song(entityId, videoId, title, artist, album, duration));
            } catch (Exception e) {
                logger.log(Level.WARNING, "skip unparsable item: " + e.getMessage());
                logger.log(Level.DEBUG, data.toString());
            }
        }
    }

    /** ytmusicapi parsers.utils.get_item_text, for artists joins every other run (separators are skipped) */
    private static String columnText(JSONArray columns, int index, boolean all) {
        if (index >= columns.length()) return "";
        JSONObject column = columns.getJSONObject(index);
        JSONObject renderer = column.has("musicResponsiveListItemFlexColumnRenderer") ?
                column.getJSONObject("musicResponsiveListItemFlexColumnRenderer") :
                column.optJSONObject("musicResponsiveListItemFixedColumnRenderer", new JSONObject());
        JSONArray runs = renderer.optJSONObject("text", new JSONObject()).optJSONArray("runs");
        if (runs == null || runs.isEmpty()) return "";
        if (!all) return runs.getJSONObject(0).optString("text", "");
        List<String> texts = new ArrayList<>();
        for (int i = 0; i < runs.length(); i += 2) {
            texts.add(runs.getJSONObject(i).optString("text", ""));
        }
        return String.join(", ", texts);
    }

    /** ytmusicapi helpers.parse_duration, "h:mm:ss" to milliseconds */
    static long parseDuration(String duration) {
        if (duration == null || duration.isBlank()) return 0;
        long seconds = 0;
        for (String part : duration.trim().split(":")) {
            seconds = seconds * 60 + Long.parseLong(part.trim());
        }
        return seconds * 1000;
    }

    /** depth first search of a json object which has the key, returns the value */
    private static Object findObjectByKey(Object node, String key) {
        if (node instanceof JSONObject object) {
            if (object.has(key)) return object.get(key);
            for (String k : object.keySet()) {
                Object found = findObjectByKey(object.get(k), key);
                if (found != null) return found;
            }
        } else if (node instanceof JSONArray array) {
            for (Object o : array) {
                Object found = findObjectByKey(o, key);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static JSONObject findObjectByKey(JSONObject node, String key) {
        return findObjectByKey((Object) node, key) instanceof JSONObject object ? object : null;
    }

    private static String findString(Object node, String key) {
        return node != null && findObjectByKey(node, key) instanceof String s ? s : null;
    }

    @Override
    public Collection<MediaItem> readTunes() throws Exception {
        return getSongs().stream().map(song -> {
            MediaItem mi = new MediaItem();
            mi.setSongArtist(song.artist());
            mi.setSongAlbum(song.album());
            mi.setItemName(song.title());
            mi.setSongTime((int) song.durationMillis());
            mi.setExternalIdentifer(song.videoId());
            return mi;
        }).collect(Collectors.toList());
    }

    /** the tune identifier is a video id. */
    @Override
    public URI getTune(String videoId) throws Exception {
        JSONObject body = new JSONObject()
                .put("videoId", videoId)
                .put("playbackContext", new JSONObject()
                        .put("contentPlaybackContext", new JSONObject()
                                .put("signatureTimestamp", cipher.getSignatureTimestamp())));
        JSONObject response = sendRequest("player", body, "");
        JSONObject status = response.optJSONObject("playabilityStatus", new JSONObject());
        if ("LOGIN_REQUIRED".equals(status.optString("status"))) {
            // uploaded songs are private, with old cookies we are not the owner anymore
            logger.log(Level.INFO, "YTM: the session is expired, reading the cookies again");
            session = readSession();
            response = sendRequest("player", body, "");
            status = response.optJSONObject("playabilityStatus", new JSONObject());
        }
        if (!"OK".equals(status.optString("status"))) {
            throw new IOException(videoId + " is not playable: " + status.optString("status") + " " + status.optString("reason"));
        }
        String url = selectAudioUrl(response.optJSONObject("streamingData", new JSONObject()).optJSONArray("adaptiveFormats"));
        if (url == null) {
            throw new IOException("no audio stream: " + videoId);
        }
        url = cipher.solve(url);
        // a plain GET is throttled to the playback speed, a "range" parameter isn't (same as yt-dlp)
        Matcher matcher = CLEN.matcher(url);
        if (matcher.find()) {
            url += "&range=0-" + (Long.parseLong(matcher.group(1)) - 1);
        }
        logger.log(Level.DEBUG, "stream: " + videoId);
        return URI.create(url);
    }

    private static final Pattern CLEN = Pattern.compile("[?&]clen=(\\d+)");

    /** @return url of the highest bitrate m4a, null if not found */
    static String selectAudioUrl(JSONArray formats) {
        if (formats == null) return null;
        String url = null;
        int bitrate = -1;
        for (int i = 0; i < formats.length(); i++) {
            JSONObject format = formats.getJSONObject(i);
            if (format.has("url") && format.optString("mimeType").startsWith("audio/mp4") && format.optInt("bitrate") > bitrate) {
                url = format.getString("url");
                bitrate = format.optInt("bitrate");
            }
        }
        return url;
    }

    @Override
    public void readTunesMemoryOptimized(Listing listing, Map<Long, String> map) throws Exception {
        List<Song> songs = getSongs();
        logger.log(Level.DEBUG, "readTunesMemoryOptimized: " + songs.size());
        AtomicLong id = new AtomicLong(1);

        for (Song song : songs) {
            ListingItem item = new ListingItem();
            item.add(new ItemKind(ItemKind.AUDIO));
            item.add(new SongDataKind(SongDataKind.UNKNOWN));
            item.add(new SongArtist(song.artist()));
            item.add(new SongArtistId(UUID.nameUUIDFromBytes(song.artist().getBytes()).getMostSignificantBits()));
            item.add(new SongSize(0x430000));
            item.add(new SongTime(song.durationMillis()));
            item.add(new SongDateAdded(System.currentTimeMillis() / 1000));
            item.add(new ItemName(song.title()));
            item.add(new SongGenre(SongGenre.NONE));
            item.add(new ContainerItemId(id.get()));
            item.add(new ItemId(id.get()));
            item.add(new SongSampleRate(SongSampleRate.KHZ_44100));
            item.add(new SongDescription("AAC audio file"));
            item.add(new SongAlbum(song.album()));
            item.add(new SongAlbumId(UUID.nameUUIDFromBytes(song.album().getBytes()).getMostSignificantBits()));
            item.add(new SongBitrate(0x80));
            item.add(new ExtendedMediaKind(ExtendedMediaKind.UNKNOWN_ONE));
            item.add(new AlbumArtist(song.artist()));
            item.add(new SortArtist(song.artist()));

            item.add(new SongDateModified(System.currentTimeMillis() / 1000 / 3600 / 24));
            item.add(new SortName(song.title()));
            item.add(new SongCodecType(SongCodecType.MP4A));
            item.add(new PersistentId(id.get()));
            item.add(new MediaKind(MediaKind.KIND_1));
            item.add(new SortAlbum(song.album()));
            item.add(new SongFormat(SongFormat.M4A));
            item.add(new SortAlbumArtist(song.artist()));
            item.add(new SongExtraData(1));
            item.add(new SongArtworkCount(0));

            listing.add(item);
            map.put(id.getAndIncrement(), song.videoId());
        }
    }
}
