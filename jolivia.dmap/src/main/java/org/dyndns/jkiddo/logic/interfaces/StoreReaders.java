package org.dyndns.jkiddo.logic.interfaces;

import java.util.List;
import java.util.ServiceConfigurationError;
import java.util.ServiceLoader;
import java.util.ServiceLoader.Provider;
import java.util.stream.Collectors;


/**
 * Finds the store readers by {@link ServiceLoader}.
 * <p>
 * A provider is a public class which has a public no-arg constructor, listed in {@code META-INF/services}.
 * System properties select one by its fully qualified or simple class name, when a property is not set
 * the first provider is used. Only the selected provider is instantiated.
 */
public final class StoreReaders {

    /** system property, the class name of {@link IMusicStoreReader} */
    public static final String MUSIC = "jolivia.musicStoreReader";

    /** system property, the class name of {@link IImageStoreReader} */
    public static final String IMAGE = "jolivia.imageStoreReader";

    private StoreReaders() {
    }

    /** @throws IllegalStateException no such provider, or it cannot be instantiated */
    public static IMusicStoreReader music() {
        return load(IMusicStoreReader.class, MUSIC);
    }

    /** @throws IllegalStateException no such provider, or it cannot be instantiated */
    public static IImageStoreReader image() {
        return load(IImageStoreReader.class, IMAGE);
    }

    private static <T> T load(Class<T> service, String property) {
        String name = System.getProperty(property, "").trim();
        try {
            List<Provider<T>> providers = ServiceLoader.load(service).stream().toList();
            return providers.stream()
                    .filter(p -> name.isEmpty() || name.equals(p.type().getName()) || name.equals(p.type().getSimpleName()))
                    .findFirst()
                    .orElseThrow(() -> new IllegalStateException("no " + service.getSimpleName() +
                            (name.isEmpty() ? "" : " named " + name + " (" + property + ")") + ", available: " +
                            providers.stream().map(p -> p.type().getName()).collect(Collectors.joining(", ", "[", "]"))))
                    .get();
        } catch (ServiceConfigurationError e) {
            // an error is easily missed by callers, and the message of the cause is what users need
            Throwable cause = e.getCause() != null ? e.getCause() : e;
            throw new IllegalStateException(service.getSimpleName() + " is not usable: " + cause.getMessage(), cause);
        }
    }
}
