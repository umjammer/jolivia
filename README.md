[![Releases](https://jitpack.io/v/umjammer/jolivia.svg)](https://jitpack.io/#umjammer/jolivia)
[![Java CI](https://github.com/umjammer/jolivia/actions/workflows/maven.yml/badge.svg)](https://github.com/umjammer/jolivia/actions/workflows/maven.yml)
[![CodeQL](https://github.com/umjammer/jolivia/actions/workflows/codeql-analysis.yml/badge.svg)](https://github.com/umjammer/jolivia/actions/workflows/codeql-analysis.yml)
![Java](https://img.shields.io/badge/Java-25-b07219)

# Jolivia

<img alt="logo" src="doc/duke_airplay.png" width="160" />

## Install

- [maven](https://jitpack.io/#umjammer/jolivia)

## Usage

```shell
$ java -cp ... org.dyndns.jkiddo.JoliviaMainer -Djava.net.preferIPv4Stack=true
```

### Select a reader

readers are found by the service loader, system properties select one by its (simple or fully qualified) class name.

| system property            | description                                                                                                 |
|----------------------------|-------------------------------------------------------------------------------------------------------------|
| `jolivia.musicStoreReader` | `YouTubeMusicStoreReader` (default), `DeskMusicStoreReader` or your own                                     |
| `jolivia.imageStoreReader` | `DeskImageStoreReader` or your own. `JoliviaMainer` shares images only when this is set                      |
| `jolivia.desk.path`        | directory for the `Desk*` readers, default is `etc`                                                         |
| `jolivia.sound.song`       | songs for the `TargetDataLine` below, words in title, artist or album (all must match), default is all songs |
| `ytmusic.artist`           | regex for artist names, `YouTubeMusicStoreReader` loads only the songs of matching artists, default is all |
| `ytmusic.album`            | same for album titles. when both are set, both must match                                                   |
| `jolivia.h2.console`      | `false` does not start the h2 web console (port 9123, open to the network without a password), default `true` |
| `jolivia.pairing.db`      | sqlite file which keeps paired remotes, `:memory:` for none, default `db` in the current directory |
| `jolivia.tray`            | `false` does not show the icon in the system tray, default `true` |

to add your own, implement `IMusicStoreReader` or `IImageStoreReader` with a public no-arg constructor
and list it in `META-INF/services/org.dyndns.jkiddo.logic.interfaces.IMusicStoreReader` (or `IImageStoreReader`).

### Capture songs by `javax.sound.sampled`

`jolivia.sound` provides a mixer named "Jolivia". no server, DAAP nor SaveOurTunes is needed.
put `jolivia.sound` and a module which has a reader (e.g. `jolivia.example`) on the classpath.

```java
Mixer.Info info = Arrays.stream(AudioSystem.getMixerInfo()).filter(i -> i.getName().equals("Jolivia")).findFirst().orElseThrow();
AudioFormat format = new AudioFormat(44100, 16, 2, true, false);
TargetDataLine line = AudioSystem.getTargetDataLine(format, info);
line.open(format);
line.start();
int length = line.read(buffer, 0, buffer.length); // -1 after the last song
```

the song list is a `Control`, available while the line is open.

```java
SongListControl songs = (SongListControl) line.getControl(SongListControlType.SONG_LIST);
List<MediaItem> list = songs.getItems();
songs.setSelectedItems(List.of(list.get(0))); // switches immediately when running. an empty list clears the selection
```

for another source, make your own `MixerProvider` which returns `new JoliviaMixer(name, reader)`. a source is a mixer,
e.g. SaveOurTunes provides one for each DAAP server.

data is not paced to the real time, `read` and `getItems` block until the library is loaded (minutes for a large one).

### List and Play on Music.app

- Jolivia

  run `org.dyndns.jkiddo.JoliviaMainer` setting `org.dyndns.jkiddo.logic.desk.YouTubeMusicStoreReader as a reader

  use the `ytmusic.artist`, `ytmusic.album` system properties to limit the number of songs

- Music.app

  click `ˇ` at right of "My Library" / select `YouTube Music Library`

### Trouble Shooting

#### when network dowsn't work

- System Settings > Privacy & Security > Local Network, then turn IntelliJ IDEA off and on again

## References

- [vavi-apps-saveourtunes](https://github.com/umjammer/vavi-apps-saveourtunes)
- [vavi-sound-airplay](https://github.com/umjammer/vavi-sound-airplay)
- https://github.com/owntone/owntone-server

## TODO

- make `db` file (sqlight?) location specifiable by a system property 

---

# [Original](https://web.archive.org/web/20070124092138/http://saveourtunes.com/)

A Java application/library implementation of the DMAP family (DAAP, DACP, DPAP) and RAOP with Guice + Jetty + Zeroconf/Bonojur (through [jmDNS](http://sourceforge.net/projects/jmdns/)). The functionality is planned to resemble what is provided by eg. [dmapd](http://www.flyn.org/projects/dmapd/index.html). It should however be thought of as an integration library, not a final application itself. jolivia is scoped to support the following proprietary protocols:

 - Digital Media Access Protocol (DMAP)
 - Digital Audio Access Protocol (DAAP)
 - Digital Photo Access Protocol (DPAP)
 - Digital Media Control Protocol (DMCP)
 - Digital Audio Control Protocol (DACP)
 - Remote Audio Output Protocol (RAOP)

## Q/A (How do I ... -)

#### Q: How do I use the DACP feature?
#### A:
I'll just give you a brief introduction to how the DACP protocol works (you can read more on [http://jsharkey.org/blog/2009/06/21/itunes-dacp-pairing-hash-is-broken/](http://jsharkey.org/blog/2009/06/21/itunes-dacp-pairing-hash-is-broken/), [http://dacp.jsharkey.org/](http://dacp.jsharkey.org/), [http://jinxidoru.blogspot.dk/2009/06/itunes-remote-pairing-code.html](http://jinxidoru.blogspot.dk/2009/06/itunes-remote-pairing-code.html) and [http://www.awilco.net/doku/dacp](http://www.awilco.net/doku/dacp)).

1. The client side of DACP announces itself through [Bonjour](http://en.wikipedia.org/wiki/Bonjour_(software) ). This is done by Jolivia
2. The announcement is 'caught/read' by iTunes. At this point you should be able to see the 'like to pair?'-button in iTunes
3. iTunes makes a request to the webservice that the client is required to implement. This service is implemented by Jolivia.
4. The service responds with a OK/NotOK if the correct pairing code is submitted and a negotiation key is stored in both Jolivia and iTunes. This is implemented by Jolivia.
5. iTunes announces itself through Bonjour as paired.
6. Joliva detects the iTunes announcement. If the iTunes library/user is detected as a paired iTunes, Jolivia initiates a session and calls the registered ClientSessionListener that is registered in the constuctor of Jolivia.

The session is your 'remote control' instance. On a session you can do the remote control stuff or eg. traverse the library. See the following code example:

```Java
@Test
public void usage() throws Exception {

    // As soon as you have entered the pairing code '1337' in iTunes the
    // registerNewSession will be invoked and the pairing will be stored in
    // a local db file and in iTunes as well. Clear the pairing in iTunes by
    // clearing all remotes in iTunes as usual. Clear the pairing in Jolivia
    // by deleting the db
    // file. Once paired every time you start iTunes this method will be
    // called. Every time the iTunes instance is
    // closed the tearDownSession will be invoked.
    new Jolivia.JoliviaBuilder().clientSessionListener(new IClientSessionListener() {

        private Session session;

        @Override
        public void tearDownSession(String server, int port) {
            // Maybe do some clean up?
            try {
                session.logout();
            } catch(Exception e) {
                // TODO Auto-generated catch block
                e.printStackTrace();
            }
        }

        @SuppressWarnings("unused")
        @Override
        public void registerNewSession(Session session) throws Exception {

            // Showcase on some actions you can do on a session ...
            // ////////////////////////////////////////
            this.session = session;

            // getUpdateBlocking blocks until an event happens in iTunes -
            // eg. pressing play, pause, etc. ...
            UpdateResponse response = this.session.getUpdateBlocking();

            Database itunesDatabase = this.session.getDatabase();

            // Get all playlists. For now the playlists only contains the
            // master playlist. This is to be expanded
            Collection<Container> playlists = itunesDatabase.getContainers();

            // Traverse the library for eg. all tracks
            for(SongArtist artist : this.session.getLibrary().getAllArtists().getBrowseArtistListing().getSongArtists()) {
                System.out.println(artist.getValue());
            }

            long itemId = 0;

            // Extract information from a generic listing
            for(ListingItem item : this.session.getLibrary().getAllTracks().getListing().getListingItems()) {
                System.out.println(item.getSpecificChunk(SongAlbum.class).getValue());
                System.out.println(item.getSpecificChunk(SongArtist.class).getValue());
                System.out.println(item.getSpecificChunk(SongTime.class).getValue());
                System.out.println(item.getSpecificChunk(SongTrackNumber.class).getValue());
                System.out.println(item.getSpecificChunk(SongUserRating.class).getValue());
                System.out.println(item.getSpecificChunk(ItemName.class).getValue());
                System.out.println(item.getSpecificChunk(ItemKind.class).getValue());
                System.out.println(item.getSpecificChunk(ItemId.class).getValue());
                itemId = item.getSpecificChunk(ItemId.class).getValue();
            }

            // Showcase on some actions you can do on speakers ...
            // ////////////////////////////////////////
            RemoteControl remoteControl = this.session.getRemoteControl();
            // Set min volume
            remoteControl.setVolume(0);
            // Set max volume
            remoteControl.setVolume(100);

            remoteControl.setVolume(0);
            // Get the master volume
            remoteControl.getMasterVolume();

            // Get all speakers visible to iTunes instance
            Collection<Speaker> speakers = remoteControl.getSpeakers();

            // Mark all speakers active meaning they are prepared for being
            // used for the iTunes instance
            for(Speaker s : speakers) {
                s.setActive(true);
            }
            // Assign all the active speakers to the iTunes instance. This
            // means that all the speakers will now be used for output
            remoteControl.setSpeakers(speakers);

            // Change the volume individually on each speaker
            speakers = remoteControl.getSpeakers();
            for(Speaker s : speakers) {
                remoteControl.setSpeakerVolume(s.getId(), 60, 50, 40, 30, 100);
            }

            session.getLibrary().getAlbumArtwork(itemId, 320, 320);
            session.getRemoteControl().fetchCover(320, 320);
        }
    }).build();
}
```

## Current functionality

 * DAAP share as provided by iTunes including Zeroconf service discovery/publication.
 * DPAP share as provided by iPhoto including Zeroconf service discovery/publication.
 * DACP pairing and remote control functions. Jolivia implements serverside and clientside, meaning that you can use Jolivia for remote control but you can also use eg. Apple Remote against it.
 * RAOP Streaming aka. Airport Express emulation.

## Planned functionality

 * RAOP client - could be implemented as in [RPlay](https://github.com/bencall/RPlay), [AirReceiver](https://github.com/fgp/AirReceiver), [AP4J-Player](https://github.com/carsonmcdonald/AP4J-Player), [qtunes](https://launchpad.net/qtunes) or [JAirPort](https://github.com/froks/JAirPort).

## Far future functionality
 * DLNA/DMAP Gateway translation.

## Inspiration
This project has found great inspiration in many projects and the people behind them, among those are the following:

 - [TunesRemote+](http://code.google.com/p/tunesremote-plus/)
 - [TunesRemote SE](http://code.google.com/p/tunesremote-se/)
 - [jems - Java Extensible Media Server](http://code.google.com/p/jems/)
 - [ytrack](http://code.google.com/p/ytrack/)
 - [RPlay](https://github.com/bencall/RPlay)
 - [AirReceiver](https://github.com/fgp/AirReceiver)
 - [AP4J-Player](https://github.com/carsonmcdonald/AP4J-Player)
 - [JAirPort](https://github.com/froks/JAirPort)
 - [rkapsi/daap](https://github.com/rkapsi/daap)
 - [qtunes](https://launchpad.net/qtunes)
 - [dmap-parser](https://github.com/mattstevens/dmap-parser)

This project is licensed under the license presented in the license.txt file. Anyone who uses Jolivia in any kind of software - being commercial or not must notify the author and submit a comment on this project site stating its usage and purpose.

Copyright 2013 [Jens Kristian Villadsen](http://www.genuswillehadus.net). 

---

<sub>image designed by @umjammer, drawn by nano banana</sub>
