package org.dyndns.jkiddo.dmp;

import java.util.Collection;

import org.dyndns.jkiddo.dmp.model.Database;


public interface ILibrary {

    /**
     * Returns the current revision of this library.
     */
    int getRevision();

    /**
     * Sets the name of this Library. Note: Library must be open or an <tt>IllegalStateException</tt> will be thrown
     */

    /**
     * Returns the name of this Library
     */
    String getName();

    /**
     * @return
     */
    Collection<Database> getDatabases();

    /**
     * Adds database to this Library (<b>NOTE</b>: only one Database per Library is supported by iTunes!)
     *
     * @param database
     */
    void addDatabase(Database database);

    /**
     * Removes database from this Library
     *
     * @param databaseId
     */
    Database getDatabase(long databaseId);

    /**
     * Returns true if this Library contains database
     *
     */


    String toString();

}