package org.dyndns.jkiddo.service.daap.server;

import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.net.URI;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

import jakarta.inject.Inject;
import jakarta.inject.Named;
import org.dyndns.jkiddo.dmap.chunks.audio.BaseContainer;
import org.dyndns.jkiddo.dmap.chunks.audio.extension.ArtworkChecksum;
import org.dyndns.jkiddo.dmap.chunks.audio.extension.SmartPlaylist;
import org.dyndns.jkiddo.dmap.chunks.audio.extension.SpecialPlaylist;
import org.dyndns.jkiddo.dmp.chunks.media.AuthenticationMethod.PasswordMethod;
import org.dyndns.jkiddo.dmp.chunks.media.ContainerCount;
import org.dyndns.jkiddo.dmp.chunks.media.DatabaseShareType;
import org.dyndns.jkiddo.dmp.chunks.media.ItemCount;
import org.dyndns.jkiddo.dmp.chunks.media.ItemId;
import org.dyndns.jkiddo.dmp.chunks.media.ItemName;
import org.dyndns.jkiddo.dmp.chunks.media.Listing;
import org.dyndns.jkiddo.dmp.chunks.media.ListingItem;
import org.dyndns.jkiddo.dmp.chunks.media.ParentContainerId;
import org.dyndns.jkiddo.dmp.chunks.media.PersistentId;
import org.dyndns.jkiddo.dmp.util.DmapUtil;
import org.dyndns.jkiddo.logic.interfaces.IMusicStoreReader;
import org.dyndns.jkiddo.service.dmap.IItemManager;
import org.dyndns.jkiddo.service.dmap.Util;


public class InMemoryMusicManager implements IItemManager {

    private static final Logger logger = System.getLogger(InMemoryMusicManager.class.getName());

    private final Listing databasesResponse;
    /** loaded in background, requests which need the library wait for it */
    private final CompletableFuture<Library> library;
    private final IMusicStoreReader storeReader;
    private final PasswordMethod passwordMethod;

    private record Library(Listing containers, Listing mediaItems, Map<Long, String> map) {}

    @Inject
    public InMemoryMusicManager(@Named(Util.APPLICATION_NAME) String applicationName, IMusicStoreReader reader, PasswordMethod pm) throws Exception {
        this.passwordMethod = pm;
        storeReader = reader;

//        map = FluentIterable.from(reader.readTunes()).transform(new Function<MediaItem, ListingItem>() {
//
//            @Override
//            public ListingItem apply(MediaItem mediaItem) {
//                ListingItem item = new ListingItem();
//                item.add(new ItemKind(ItemKind.AUDIO));
//                item.add(new ItemId(id.getAndIncrement()));
//                item.add(new SongAlbum(mediaItem.getSongAlbum()));
//                item.add(new SongArtist(mediaItem.getSongArtist()));
//                item.add(new ItemName(mediaItem.getItemName()));
//                item.add(new SongFormat(SongFormat.MP3));
//                item.add(new SongSampleRate(SongSampleRate.KHZ_44100));
//                item.add(new SongTime(mediaItem.getSongTime()));
//                item.add(new SongComment(mediaItem.getExternalIdentifer()));
//                return item;
//            }
//        }).uniqueIndex(new Function<ListingItem, Long>() {
//
//            @Override
//            public Long apply(ListingItem input) {
//                return Long.valueOf(input.getSpecificChunk(ItemId.class).getValue());
//            }
//        });
//
//        Listing mediaItemslisting = new Listing();
        //
        // for(ListingItem v : map.values()) { mediaItemslisting.add(v); }
        //
//        UnmodifiableIterator<ListingItem> coll = map.values().iterator();
//        for (int i = 0; i < 100; i++) {
//            if (coll.hasNext()) {
//                mediaItemslisting.add(coll.next());
//            }
//        }

        Listing databaselisting = new Listing();
        ListingItem databaselistingItem = new ListingItem();
        databaselistingItem.add(new ItemId(1));
        databaselistingItem.add(new PersistentId(Util.toServerId("database", applicationName)));
        databaselistingItem.add(new DatabaseShareType(DatabaseShareType.LOCAL));
        databaselistingItem.add(new ArtworkChecksum(1));
        // aeIM 8 random bytes
        databaselistingItem.add(new ItemName(applicationName));
        databaselistingItem.add(new ItemCount(2));
        databaselistingItem.add(new ContainerCount(2));
//		databaselistingItem.add(new ExtendedMediaKind(ExtendedMediaKind.UNKNOWN_ONE));
        databaselisting.add(databaselistingItem);
        databasesResponse = databaselisting;

        library = CompletableFuture.supplyAsync(() -> load(applicationName), task -> {
            Thread thread = new Thread(task, "music-library-loader");
            thread.setDaemon(true);
            thread.start();
        });
    }

    private Library load(String applicationName) {
        Listing mediaItems = new Listing();
        Map<Long, String> map = new HashMap<>();
        try {
            storeReader.readTunesMemoryOptimized(mediaItems, map);
        } catch (Exception e) {
            logger.log(Level.ERROR, "could not load the music library: " + e.getMessage(), e);
            throw new CompletionException(e);
        }
        logger.log(Level.INFO, "music library is ready: " + map.size() + " songs");

        Listing containerlisting = new Listing();
        // Base container
        {
            ListingItem containerlistingItem = new ListingItem();
            containerlistingItem.add(new ItemId(1));
            containerlistingItem.add(new ItemName(applicationName + "'s library"));
            containerlistingItem.add(new PersistentId(1));
            containerlistingItem.add(new ItemCount(map.size()));
            containerlistingItem.add(new ParentContainerId(0));
            containerlistingItem.add(new BaseContainer(1));
//			containerlistingItem.add(new EditCommandSupported(3));
            containerlisting.add(containerlistingItem);
        }

        {
            ListingItem containerlistingItem = new ListingItem();
            containerlistingItem.add(new ItemId(2));
            containerlistingItem.add(new ItemName("Music"));
            containerlistingItem.add(new PersistentId(2));
            containerlistingItem.add(new SmartPlaylist(true));
            containerlistingItem.add(new SpecialPlaylist(SpecialPlaylist.MUSIC_LIBRARY));
            containerlistingItem.add(new ItemCount(map.size()));
            containerlistingItem.add(new ParentContainerId(0));
            containerlisting.add(containerlistingItem);
        }

//        {
//            final ListingItem containerlistingItem = new ListingItem();
//            containerlistingItem.add(new ItemId(3));
//            containerlistingItem.add(new PersistentId(149483765));
//            containerlistingItem.add(new ItemName("Movies"));
//            containerlistingItem.add(new SmartPlaylist(true));
//            containerlistingItem.add(new ParentContainerId(0));
//            containerlistingItem.add(new SpecialPlaylist(SpecialPlaylist.MOVIES_LIBRARY));
//            containerlistingItem.add(new EditCommandSupported(0));
//            containerlistingItem.add(new ItemCount(0));
//            containerlisting.add(containerlistingItem);
//        }
        return new Library(containerlisting, mediaItems, map);
    }

    @Override
    public PasswordMethod getAuthenticationMethod() {
        return passwordMethod;
    }

    @Override
    public long getSessionId(String remoteHost) {
        return 1681801861;
    }

    @Override
    public void waitForUpdate() {
        try {
            Thread.sleep(100000000);
        } catch (InterruptedException ie) {
            logger.log(Level.ERROR, ie.getMessage(), ie);
            Thread.currentThread().interrupt();
        }
    }

    @Override
    public long getRevision(String remoteHost, long sessionId) {
        return 42;
    }

    @Override
    public Listing getContainers(long databaseId, Iterable<String> parameters) throws SQLException {
        return library.join().containers();
    }

    @Override
    public Listing getMediaItems(long databaseId, long containerId, Iterable<String> parameters) throws SQLException {
        if (containerId == 1 || containerId == 2 || containerId == 3)
            return library.join().mediaItems();
        else {
            return new Listing();
        }
    }

    @Override
    public Listing getMediaItems(long databaseId, Iterable<String> parameters) throws SQLException {
        return library.join().mediaItems();
    }

    @Override
    public Listing getDatabases() throws SQLException {
        return databasesResponse;
    }

    @Override
    public byte[] getItemAsByteArray(long databaseId, long itemId) {
        try {
            String identifier = library.join().map().get(itemId);
            URI uri = storeReader.getTune(identifier);
            return DmapUtil.uriTobuffer(uri);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
