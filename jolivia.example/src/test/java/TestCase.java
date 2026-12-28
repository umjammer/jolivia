import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.concurrent.CountDownLatch;

import org.dyndns.jkiddo.JoliviaMainer;
import vavi.util.properties.annotation.Property;
import vavi.util.properties.annotation.PropsEntity;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;


@PropsEntity(url = "file:local.properties")
class TestCase {

    static boolean localPropertiesExists() {
        return Files.exists(Paths.get("local.properties"));
    }

    @Property
    String album;

    @Property
    String artist;

    @BeforeEach
    void setup() throws Exception {
        if (localPropertiesExists()) {
            PropsEntity.Util.bind(this);
        }

        if (album != null && !album.isEmpty()) {
            System.setProperty("ytmusic.album", album);
        }
        if (artist != null && !artist.isEmpty()) {
            System.setProperty("ytmusic.artist", artist);
        }
    }

    @Test
    @EnabledIfSystemProperty(named = "vaiv.test", matches = "ide")
    void test1() throws Exception {
        JoliviaMainer.main(new String[] {});

        CountDownLatch cdl = new CountDownLatch(1);
        cdl.await();
    }
}
