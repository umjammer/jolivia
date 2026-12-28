package org.dyndns.jkiddo.service.daap.server;

import java.net.URI;
import java.time.Duration;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import com.google.common.collect.Iterables;
import org.dyndns.jkiddo.dmp.chunks.media.AuthenticationMethod.PasswordMethod;
import org.dyndns.jkiddo.dmp.chunks.media.Listing;
import org.dyndns.jkiddo.dmp.chunks.media.ListingItem;
import org.dyndns.jkiddo.dmp.chunks.media.PersistentId;
import org.dyndns.jkiddo.dmp.model.MediaItem;
import org.dyndns.jkiddo.logic.interfaces.IMusicStoreReader;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;


class InMemoryMusicManagerTest {

    interface Loader {
        void load(Listing listing, Map<Long, String> map) throws Exception;
    }

    static InMemoryMusicManager manager(Loader loader) throws Exception {
        return manager("test", loader);
    }

    static InMemoryMusicManager manager(String name, Loader loader) throws Exception {
        return new InMemoryMusicManager(name, new IMusicStoreReader() {
            @Override
            public void readTunesMemoryOptimized(Listing listing, Map<Long, String> map) throws Exception {
                loader.load(listing, map);
            }

            @Override
            public Collection<MediaItem> readTunes() {
                return List.of();
            }

            @Override
            public URI getTune(String tuneIdentifier) {
                return null;
            }
        }, PasswordMethod.NO_PASSWORD);
    }

    @Test
    void loadsInBackground() throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        // the constructor and the databases don't wait
        InMemoryMusicManager manager = assertTimeoutPreemptively(Duration.ofSeconds(5), () -> {
            InMemoryMusicManager m = manager((listing, map) -> {
                latch.await();
                listing.add(new ListingItem());
                map.put(1L, "id");
            });
            assertEquals(1, Iterables.size(m.getDatabases().getListingItems()));
            return m;
        });

        // the items do
        CompletableFuture<Integer> items = CompletableFuture.supplyAsync(() -> {
            try {
                return Iterables.size(manager.getMediaItems(1, List.of()).getListingItems());
            } catch (Exception e) {
                throw new CompletionException(e);
            }
        });
        assertThrows(TimeoutException.class, () -> items.get(300, TimeUnit.MILLISECONDS));
        latch.countDown();
        assertEquals(1, items.get(5, TimeUnit.SECONDS));
        assertEquals(2, Iterables.size(manager.getContainers(1, List.of()).getListingItems()));
    }

    static long persistentId(String name) throws Exception {
        return manager(name, (listing, map) -> {}).getDatabases().getListingItems().iterator().next()
                .getSpecificChunk(PersistentId.class).getValue();
    }

    /** a client takes servers with the same id for one */
    @Test
    void databaseIdIsOfTheServer() throws Exception {
        assertEquals(persistentId("a"), persistentId("a"));
        assertNotEquals(persistentId("a"), persistentId("b"));
    }

    @Test
    void failureIsReported() throws Exception {
        InMemoryMusicManager manager = manager((listing, map) -> { throw new java.io.IOException("offline"); });
        assertThrows(CompletionException.class, () -> manager.getMediaItems(1, List.of()));
    }
}
