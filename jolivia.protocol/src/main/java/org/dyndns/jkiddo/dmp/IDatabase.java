package org.dyndns.jkiddo.dmp;

import java.util.Collection;

import org.dyndns.jkiddo.dmp.model.Container;
import org.dyndns.jkiddo.dmp.model.MediaItem;


public interface IDatabase {

    /**
     * Returns the unique id of this Database
     *
     * @return unique id of this Database
     */
    long getItemId();

    /**
     * Returns the name of this Database.
     *
     * @return name of this Database
     */
    String getName();

    /**
     * The persistent id of this Database. Unused at the moment!
     *
     * @return the persistent id of this Database
     */
    long getPersistentId();

    /**
     * Returns the master Playlist. The master Playlist is created automatically by the Database! There's no technical difference between a master Playlist and a usual Playlist except that it cannot be removed from the Database.
     *
     * @return the master Playlist
     */
    Container getMasterContainer();

    /**
     * Returns an unmodifiable Set with all Playlists in this Database
     *
     * @return unmodifiable Set of Playlists
     */
    Collection<Container> getContainers();

    /**
     * Adds playlist to this Database
     *
     * @param playlist the Playliost to add
     */
    void addPlaylist(Container playlist);

    /**
     * Removes playlist from this Database
     *
     * @param txn
     *            a Transaction
     * @param playlist
     *            the Playlist to remove
     */

    /**
     * Returns the number of Playlists in this Database
     */
    int getPlaylistCount();

    /**
     * Returns true if playlist is in this Database
     *
     * @param playlist
     * @return true if Database contains playlist
     */


    /**
     * Returns all Songs in this Database
     */
    Collection<MediaItem> getItems();

    /**
     * Returns the number of Songs in this Database
     */
    int getSongCount();

    /**
     * Returns true if song is in this Database
     */

    /**
     * Adds Song to all Playlists
     *
     * @param songs
     */

    void setMediaItems(Collection<MediaItem> songs);

    /**
     * Removes Song from all Playlists
     *
     * @param txn
     * @param song
     */


    /**
     * Gets and returns a Song by its ID
     *
     * @param songId
     * @return
     */

    /**
     * Gets and returns a Playlist by its ID
     *
     * @param playlistId
     * @return
     */
    Container getContainer(long playlistId);

}