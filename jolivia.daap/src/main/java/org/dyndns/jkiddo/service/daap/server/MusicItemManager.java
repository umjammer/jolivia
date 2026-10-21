package org.dyndns.jkiddo.service.daap.server;

import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.lang.annotation.Annotation;
import java.lang.reflect.Field;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.google.common.base.Function;
import com.google.common.base.Optional;
import com.google.common.base.Predicates;
import com.google.common.collect.FluentIterable;
import com.google.common.collect.ImmutableCollection;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.Iterables;
import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import com.google.common.collect.Table;
import com.j256.ormlite.dao.Dao;
import com.j256.ormlite.dao.DaoManager;
import com.j256.ormlite.field.DatabaseField;
import com.j256.ormlite.support.ConnectionSource;
import com.j256.ormlite.table.TableUtils;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import org.dyndns.jkiddo.dmp.IDmapProtocolDefinition;
import org.dyndns.jkiddo.dmp.IDmapProtocolDefinition.DmapChunkDefinition;
import org.dyndns.jkiddo.dmp.chunks.AbstractChunk;
import org.dyndns.jkiddo.dmp.chunks.media.AuthenticationMethod.PasswordMethod;
import org.dyndns.jkiddo.dmp.chunks.media.ContainerCount;
import org.dyndns.jkiddo.dmp.chunks.media.ItemCount;
import org.dyndns.jkiddo.dmp.chunks.media.ItemId;
import org.dyndns.jkiddo.dmp.chunks.media.ItemKind;
import org.dyndns.jkiddo.dmp.chunks.media.ItemName;
import org.dyndns.jkiddo.dmp.chunks.media.Listing;
import org.dyndns.jkiddo.dmp.chunks.media.ListingItem;
import org.dyndns.jkiddo.dmp.chunks.media.PersistentId;
import org.dyndns.jkiddo.dmp.model.Container;
import org.dyndns.jkiddo.dmp.model.Database;
import org.dyndns.jkiddo.dmp.model.Library;
import org.dyndns.jkiddo.dmp.model.MediaItem;
import org.dyndns.jkiddo.dmp.util.DmapUtil;
import org.dyndns.jkiddo.logic.interfaces.IMusicStoreReader;
import org.dyndns.jkiddo.service.dmap.IItemManager;
import org.dyndns.jkiddo.service.dmap.Util;


public class MusicItemManager implements IItemManager {

    private static final Logger logger = System.getLogger(MusicItemManager.class.getName());

    private final IMusicStoreReader reader;
    // private final Map<MediaItem, IMusicItem> itemToIMusicItem;

    private final PasswordMethod passwordMethod;

    private final Dao<Library, Integer> libraryDao;
    private final Dao<Database, Integer> databaseDao;
    private final Dao<Container, Integer> containerDao;
    private final Dao<MediaItem, Integer> mediaItemDao;
    private final ConnectionSource connectionSource;

    private final ImmutableMap<Class<?>, Map<DmapChunkDefinition, Field>> definitionToFieldsMap;

    private final ImmutableCollection<IDmapProtocolDefinition.DmapChunkDefinition> libraryAnnotations = findDbStructureFields(Library.class);
    private final ImmutableCollection<IDmapProtocolDefinition.DmapChunkDefinition> databaseAnnotations = findDbStructureFields(Database.class);
    private final ImmutableCollection<IDmapProtocolDefinition.DmapChunkDefinition> containerAnnotations = findDbStructureFields(Container.class);
    private final ImmutableCollection<IDmapProtocolDefinition.DmapChunkDefinition> mediaItemAnnotations = findDbStructureFields(MediaItem.class);

    private final ImmutableMap<Class<?>, ImmutableCollection<IDmapProtocolDefinition.DmapChunkDefinition>> definitionsTable =
            new ImmutableMap.Builder<Class<?>, ImmutableCollection<IDmapProtocolDefinition.DmapChunkDefinition>>()
                    .put(Library.class, libraryAnnotations)
                    .put(Database.class, databaseAnnotations)
                    .put(Container.class, containerAnnotations)
                    .put(MediaItem.class, mediaItemAnnotations).build();

    private final Table<Integer, String, Class<? extends AbstractChunk>> annotatedtable;

    @Inject
    public MusicItemManager(@Named(Util.APPLICATION_NAME) String applicationName,
                            IMusicStoreReader reader,
                            PasswordMethod pm,
                            ConnectionSource connectionSource,
                            Table<Integer, String, Class<? extends AbstractChunk>> annotatedtable) throws Exception {
        this.connectionSource = connectionSource;

        clearAll();

        databaseDao = DaoManager.createDao(this.connectionSource, Database.class);
        containerDao = DaoManager.createDao(this.connectionSource, Container.class);
        mediaItemDao = DaoManager.createDao(this.connectionSource, MediaItem.class);
        libraryDao = DaoManager.createDao(this.connectionSource, Library.class);

        TableUtils.createTableIfNotExists(this.connectionSource, Library.class);
        TableUtils.createTableIfNotExists(this.connectionSource, Database.class);
        TableUtils.createTableIfNotExists(this.connectionSource, Container.class);
        TableUtils.createTableIfNotExists(this.connectionSource, MediaItem.class);

        Library library = new Library(applicationName);
        Database database = new Database(applicationName, "music", library);
        Container container = new Container("MasterPlaylist", -1, -1, database, 1);

        libraryDao.createIfNotExists(library);
        databaseDao.createIfNotExists(database);
        containerDao.createIfNotExists(container);
        databaseDao.refresh(database);

        this.annotatedtable = annotatedtable;
        this.passwordMethod = pm;
        this.reader = reader;

//        this.itemToIMusicItem = Maps.uniqueIndex(reader.readTunes(), new Function<IMusicItem, MediaItem>() {
//            @Override
//            public MediaItem apply(IMusicItem iMusicItem) {
//                MediaItem item = new MediaItem(database);
//                item.setExternalIdentifer(externalIdentifer);
//                item.setItemKind(new ItemKind(ItemKind.AUDIO).getValue());
//                item.setSongAlbum(new SongAlbum(iMusicItem.getAlbum()).getValue());
//                item.setSongArtist(new SongArtist(iMusicItem.getArtist()).getValue());
//                if (Strings.isNullOrEmpty(iMusicItem.getTitle())) {
//                    logger.log(Level.WARNING, "Name of " + iMusicItem + " was null. Song/Item may not be displayed");
//                }
//                item.setItemName(new ItemName(iMusicItem.getTitle()).getValue());
//                item.setMediaFormat(new SongFormat(SongFormat.MP3).getValue());
//                item.setSongSampleRate(new SongSampleRate(SongSampleRate.KHZ_44100).getValue());
//                item.setSongTime(new SongTime(iMusicItem.getDuration()).getValue()); // if musicItem has album art remember the following: // // new SongExtraData(1); // new ArtworkChecksum(); 4 bytes // new SongArtworkCount(1);
//                return item;
//            }
//        });

        Map<Class<?>, Map<DmapChunkDefinition, Field>> _definitionToFieldsMap = Maps.newHashMap();

        _definitionToFieldsMap.put(MediaItem.class, definitionToField(MediaItem.class, mediaItemAnnotations));
        _definitionToFieldsMap.put(Container.class, definitionToField(Container.class, containerAnnotations));

        definitionToFieldsMap = new ImmutableMap.Builder<Class<?>, Map<DmapChunkDefinition, Field>>().putAll(_definitionToFieldsMap).build();

        // for(MediaItem item : itemToIMusicItem.keySet())
        for (MediaItem item : reader.readTunes()) {
            item.setDatabase(database);
            item.setItemKind(ItemKind.AUDIO);
            mediaItemDao.createIfNotExists(item);
        }
    }

    private void clearAll() throws SQLException {
        TableUtils.dropTable(this.connectionSource, Library.class, true);
        TableUtils.dropTable(this.connectionSource, Database.class, true);
        TableUtils.dropTable(this.connectionSource, Container.class, true);
        TableUtils.dropTable(this.connectionSource, MediaItem.class, true);
    }

    @Override
    public PasswordMethod getAuthenticationMethod() {
        return passwordMethod;
    }

    @Override
    public long getSessionId(String remoteHost) {
        return 496020286;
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
    public Listing getDatabases() throws SQLException {
        Listing listing = new Listing();

        for (Database database : databaseDao.queryForAll()) {
            ListingItem listingItem = new ListingItem();
            listingItem.add(new ItemId(database.getItemId()));
            listingItem.add(new PersistentId(database.getPersistentId()));
            listingItem.add(new ItemName(database.getName()));
            listingItem.add(new ItemCount(database.getMasterContainer().getMediaItems().size()));
            listingItem.add(new ContainerCount(database.getContainers().size()));
            listing.add(listingItem);
        }
        return listing;
    }

    private Library getLibrary() throws SQLException {
        List<Library> libraries = libraryDao.queryForAll();
        if (libraries.size() == 1) {
            return libraryDao.queryForAll().getFirst();
        } else
            throw new RuntimeException("Multiple libraries is currently not supported");
    }

//    @Override
//    public Database getDatabase(long databaseId) throws SQLException {
//        return databaseDao.queryForId((int) databaseId);
//    }

    @Override
    public byte[] getItemAsByteArray(long databaseId, long itemId) {
        try {
            MediaItem song = mediaItemDao.queryBuilder().where().eq("database_id", databaseId).and().idEq((int) itemId).queryForFirst();
            return DmapUtil.uriTobuffer(reader.getTune(song.getExternalIdentifer()));
            //return DmapUtil.uriTobuffer(reader.getTune(itemToIMusicItem.get(song)));
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    @Override
    public Listing getContainers(long databaseId, Iterable<String> parameters) throws SQLException {
        ImmutableCollection<DmapChunkDefinition> queryParameters = parameters2Definition(parameters, Container.class);
        List<Container> containers = containerDao.queryBuilder().where().eq("database_id", databaseId).query();
        return generateListing(queryParameters, containers);
    }

    private <T> ListingItem transformEntity(ImmutableCollection<DmapChunkDefinition> queryParameters, T input) {
        ListingItem item = new ListingItem();
        for (DmapChunkDefinition param : queryParameters) {
            // build query ...
            // and parse it
            Class<? extends AbstractChunk> chunkClass = annotatedtable.get(DmapUtil.toContentCodeNumber(param.getShortname()), param.getLongname());
            try {
                AbstractChunk chunk = chunkClass.getDeclaredConstructor().newInstance();
                Field field = definitionToFieldsMap.get(input.getClass()).get(param);
                if (field != null) {
                    field.setAccessible(true);
                    Object value = field.get(input);

                    // The following 'if-else' statements handles references
                    if (value instanceof Database) {
                        //chunk.setObjectValue(((Database) value).getItemId());
                    }
                    if (value instanceof Container) {
                        //chunk.setObjectValue(((Container) value).getItemId());
                    } else {
                        chunk.setObjectValue(value);
                    }
                    item.add(chunk);
                }
            } catch (Exception e) {
                logger.log(Level.ERROR, e.getMessage(), e);
            }
        }
        return item;
    }

    @Override
    public Listing getMediaItems(long databaseId, long containerId, Iterable<String> parameters) throws SQLException {
        ImmutableCollection<DmapChunkDefinition> queryParameters = parameters2Definition(parameters, MediaItem.class);
        List<MediaItem> mediaItems = mediaItemDao.queryBuilder().where().eq("database_id", databaseId).and().eq("container_id", containerId).query();
        return generateListing(queryParameters, mediaItems);
    }

    private <T> Listing generateListing(ImmutableCollection<DmapChunkDefinition> queryParameters, List<T> entities) {
        FluentIterable<ListingItem> listings = FluentIterable.from(entities).transform(input -> transformEntity(queryParameters, input));
        Listing listing = new Listing();
        for (ListingItem listingItem : listings) {
            listing.add(listingItem);
        }

        return listing;
    }

    @Override
    public Listing getMediaItems(long databaseId, Iterable<String> parameters) throws SQLException {
        return getMediaItems(databaseId, getLibrary().getDatabase(databaseId).getMasterContainer().getItemId(), parameters);
    }

    private ImmutableCollection<IDmapProtocolDefinition.DmapChunkDefinition> parameters2Definition(Iterable<String> parameters, Class<?> clazz) {

        if (Iterables.size(parameters) == 1 && "all".equalsIgnoreCase(parameters.iterator().next())) {
            return definitionsTable.get(clazz);
        } else {
            ImmutableCollection<DmapChunkDefinition> collection = definitionsTable.get(clazz);
            return new ImmutableList.Builder<IDmapProtocolDefinition.DmapChunkDefinition>().addAll(
                    FluentIterable
                            .from(parameters)
                            .transform(inputName -> Iterables.tryFind(collection, input -> input.getLongname().equals(inputName)).orNull()).filter(Predicates.notNull())).build();
        }
    }

    private ImmutableCollection<IDmapProtocolDefinition.DmapChunkDefinition> findDbStructureFields(Class<?> clazz) {
        ArrayList<DmapChunkDefinition> collection = Lists.newArrayList(DmapChunkDefinition.values());

        return new ImmutableList.Builder<IDmapProtocolDefinition.DmapChunkDefinition>().addAll(
                FluentIterable
                        .from(Lists.newArrayList(clazz.getDeclaredFields()))
                        .transform((Function<Field, Annotation>) input -> input.getAnnotation(DatabaseField.class)).filter(Predicates.notNull()).transform(input -> {
                            DatabaseField correctAnnotation = (DatabaseField) input;
                            Optional<DmapChunkDefinition> result = Iterables.tryFind(collection, input1 -> input1.getLongname().equals(correctAnnotation.columnName()));
            return result.orNull();
        }).filter(Predicates.notNull())).build();
    }

    private Map<DmapChunkDefinition, Field> definitionToField(Class<?> clazz, ImmutableCollection<IDmapProtocolDefinition.DmapChunkDefinition> definitions) {
        HashMap<DmapChunkDefinition, Field> map = Maps.newHashMap();
        for (DmapChunkDefinition def : definitions) {
            for (Field f : clazz.getDeclaredFields()) {
                DatabaseField dbAnnotation = f.getAnnotation(DatabaseField.class);
                if (dbAnnotation != null && def.getLongname().equals(dbAnnotation.columnName())) {
                    map.put(def, f);
                }
            }
        }
        return map;
    }
}
