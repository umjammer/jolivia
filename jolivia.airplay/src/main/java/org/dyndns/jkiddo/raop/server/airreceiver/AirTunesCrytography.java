/*
 * This file is part of AirReceiver.
 *
 * AirReceiver is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * AirReceiver is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with AirReceiver.  If not, see <http://www.gnu.org/licenses/>.
 */

package org.dyndns.jkiddo.raop.server.airreceiver;

import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.Provider;
import java.security.interfaces.RSAPrivateKey;
import java.security.spec.KeySpec;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.crypto.Cipher;
import javax.crypto.CipherSpi;


public final class AirTunesCrytography {

    private static final Logger logger = System.getLogger(AirTunesCrytography.class.getName());

    /**
     * The JCA/JCE Provider who supplies the necessary cryptographic algorithms
     */
    private static final Provider Provider = new org.bouncycastle.jce.provider.BouncyCastleProvider();

    /**
     * The AirTunes private key in PEM-encoded PKCS#8 format. Original Key from shairport was in PEM-encoded PKCS#1 format
     */
    private static final String PrivateKeyData = """
            MIIEvwIBADANBgkqhkiG9w0BAQEFAASCBKkwggSlAgEAAoIBAQDn10TyouJ4i2wf
            VaCOtwVEqPp5RaqL5sYs5fUcvdTcaEL+PRCD3S7ewb/UJS3ALm85i98OYUjqhIVe
            LkQtptYmZPZ0ofMEkpreT2iT7y325xGox3oNkcnZgIIuUNEpIq/qQOqfDhTA92k4
            xfOIL8AyPdn+VRVfUbtZIcIBYp/XM1LV4u+qv5ugSNe4E6K2dn9sPM8etM5nPQN7
            DS6jDF//6wb40Ird5AlXGpxon+8QcohV3Yz7movvXIlD7ztfqhXd5pi+3fNZlgPr
            Pm9hNyu2KPZVn1maeL9QBoeqf0l2wFYtQSlW+JieGKY1W9gVl4JeD8h1ND7HghF2
            Jc2/mER7AgMBAAECggEBAOXwDHL1d9YEuaTOQSKqhLAXQ+yZWs/Mf0qyfAsYf5Bm
            W+NZ3xJZgY3u7XnTse+EXk3d2smhVTc7XicNjhMVABouUn1UzfkACldovJjURGs3
            u70Asp3YtTBiEzsqbnf07jJQViKQTacg+xwSwDmW2nE6BQYJjtvt7Pk20PqcvVkp
            q7Dto1eZUC+YlNy4/FaaiS0XeAMkorbDFm40ZwkTS4VAQbhncGtY/vKg25Ird2KL
            aOaWk8evQ78qc9C3Mjd6C6F7RPBR6b95hJ3LMzJXH9inCTPC1gvexHmTSj2spAu2
            8vN8Cp0HEG6tyLNpoD8vQciACY6K3UYkDaxozFNU82ECgYEA9+C/Wh5nGDGai2IJ
            wxcURARZ+XOFZhOxeuFQi7PmMW5rf0YtL31kQSuEt2vCPysMNWJFUnmyQ6n3MW+V
            gAezTGH3aOLUTtX/KycoF+wys+STkpIo+ueOd0yg9169adWSAnmPEW42DGQ4sy4b
            2LncHjIy8NMJGIg8xD743aIsNpECgYEA72//+ZTx5WRBqgA1/RmgyNbwI3jHBYDZ
            xIQgeR30B8WR+26/yjIsMIbdkB/S+uGuu2St9rt5/4BRvr0M2CCriYdABgGnsv6T
            kMrMmsq47Sv5HRhtj2lkPX7+D11W33V3otA16lQT/JjY8/kI2gWaN52kscw48V1W
            CoPMMXFTyEsCgYEA0OuvvEAluoGMdXAjNDhOj2lvgE16oOd2TlB7t9Pf78fWeMZo
            LT+tcTRBvurnJKCewJvcO8BwnJEz1Ins4qUa3QUxJ0kPkobRc8ikBU3CCldcfkwM
            mDT0od6HSRej5ADq+IUGLbXLfjQ2iecR91/ng9fhkZL9dpzVQr6kuQEH7NECgYB/
            QBjcfeopLaUwQjhvMQWgd4rcbz3mkNordMUFWYPt9XRmGi/Xt96AU8zA4gjwyKxi
            b1l9PZnSzlGjezmuS36e8sB18L89g8rNMtqWkZLCiZI1glwH0c0yWaGQbNzUmcth
            PiLJTLHqlxkGYJ3xsPSLBj8XNyA0NpSZtf35cO9EDQKBgQCQTukg+UTvWq98lCCg
            D16bSAgsC4Tg+7XdoqImd9+3uEiNsr7mTJvdPKxm+jIOdvcc4q8icru9dsq5TghK
            DEHZsHcdxjNAwazPWonaAbQ3mG8mnPDCFuFeoUoDjNppKvDrbbAOeIArkyUgTS0g
            Aoo/jLE0aOgPZBiOEEa6G+RYpg==
            """;

    /**
     * The AirTunes private key as an instance of {@link java.security.interfaces.RSAPrivateKey}
     */
    public static final RSAPrivateKey PrivateKey = rsaPrivateKeyDecode(PrivateKeyData);

    private static final Pattern s_transformation_pattern = Pattern.compile("^([A-Za-z0-9_.-]+)(/([A-Za-z0-9_.-]+)/([A-Za-z0-9_.-]+))?");
    /**
     * Replacement for JCA/JCE's {@link javax.crypto.Cipher#getInstance}. The original method only accepts JCE providers from signed jars, which prevents us from bundling our cryptography provider Bouncy Caster with the application.
     *
     * @param transformation
     *            the transformation to find an implementation for
     */

    /**
     * Class is not meant to be instantiated
     */
    private AirTunesCrytography() {
        throw new RuntimeException();
    }

    public static Cipher getCipher(String transformation) {
        try {
            /* The provider's jar is signed, so the regular API works. The reflective way below is denied by recent JVMs */
            return Cipher.getInstance(transformation, Provider);
        } catch (GeneralSecurityException | SecurityException e) {
            logger.log(Level.DEBUG, "Cipher.getInstance() failed for " + transformation + ", falling back to reflection", e);
        }

        try {
            /* Split the transformation into algorithm, mode and padding */

            Matcher transformation_matcher = s_transformation_pattern.matcher(transformation.toUpperCase());
            if (!transformation_matcher.matches())
                throw new RuntimeException("Transformation " + transformation + " is invalid");

            String algorithm = transformation_matcher.group(1);
            String mode = transformation_matcher.group(3);
            String padding = transformation_matcher.group(4);
            boolean isBareAlgorithm = (mode == null) && (padding == null);

            /* Build the property values we need to search for. */

            String algorithmModePadding = !isBareAlgorithm ? algorithm + "/" + mode + "/" + padding : null;
            String algorithmMode = !isBareAlgorithm ? algorithm + "/" + mode : null;
            String algorithmPadding = !isBareAlgorithm ? algorithm + "//" + padding : null;

            /*
             * Search the provider for implementations. We ask for more specific (i.e matching the requested mode and or padding) implementation first, then fall back to more generals ones which we then must configure for the mode and padding.
             */

            CipherSpi cipherSpi;

            if (!isBareAlgorithm && (resolveProperty(Provider, "Cipher", algorithmModePadding) != null)) {
                @SuppressWarnings("unchecked") Class<? extends CipherSpi> cipherSpiClass = (Class<? extends CipherSpi>) Class.forName(resolveProperty(Provider, "Cipher", algorithmModePadding));
                cipherSpi = cipherSpiClass.getDeclaredConstructor().newInstance();
            } else if (!isBareAlgorithm && (resolveProperty(Provider, "Cipher", algorithmMode) != null)) {
                @SuppressWarnings("unchecked") Class<? extends CipherSpi> cipherSpiClass = (Class<? extends CipherSpi>) Class.forName(resolveProperty(Provider, "Cipher", algorithmMode));
                cipherSpi = cipherSpiClass.getDeclaredConstructor().newInstance();
                if (!isBareAlgorithm)
                    cipherSpiSetPadding(cipherSpi, padding);
            } else if (!isBareAlgorithm && (resolveProperty(Provider, "Cipher", algorithmPadding) != null)) {
                @SuppressWarnings("unchecked") Class<? extends CipherSpi> cipherSpiClass = (Class<? extends CipherSpi>) Class.forName(resolveProperty(Provider, "Cipher", algorithmPadding));
                cipherSpi = cipherSpiClass.getDeclaredConstructor().newInstance();
                if (!isBareAlgorithm)
                    cipherSpiSetMode(cipherSpi, mode);
            } else if (resolveProperty(Provider, "Cipher", algorithm) != null) {
                @SuppressWarnings("unchecked") Class<? extends CipherSpi> cipherSpiClass = (Class<? extends CipherSpi>) Class.forName(resolveProperty(Provider, "Cipher", algorithm));
                cipherSpi = cipherSpiClass.getDeclaredConstructor().newInstance();
                if (!isBareAlgorithm) {
                    cipherSpiSetMode(cipherSpi, mode);
                    cipherSpiSetPadding(cipherSpi, padding);
                }
            } else {
                throw new RuntimeException("Provider " + Provider.getName() + " (" + Provider.getClass() + ") does not implement " + transformation);
            }

            /* Create a {@link javax.crypto.Cipher} instance from the {@link javax.crypto.CipherSpi} the provider gave us */

            logger.log(Level.INFO, "Using SPI " + cipherSpi.getClass() + " for " + transformation);
            return getCipher(cipherSpi, transformation.toUpperCase());
        } catch (RuntimeException | Error e) {
            throw e;
        } catch (Throwable e) {
            throw new RuntimeException("Provider " + Provider.getName() + " (" + Provider.getClass() + ") failed to instanciate " + transformation, e);
        }
    }

    /**
     * Converts a PEM-encoded PKCS#8 private key into an RSAPrivateKey instance useable with JCE
     *
     * @param privateKey private key in PKCS#8 format and PEM-encoded
     * @return RSAPrivateKey instance containing the key
     */
    private static RSAPrivateKey rsaPrivateKeyDecode(String privateKey) {
        try {
            KeyFactory keyFactory = KeyFactory.getInstance("RSA");
            KeySpec ks = new PKCS8EncodedKeySpec(Base64.decodePadded(privateKey));
            return (RSAPrivateKey) keyFactory.generatePrivate(ks);
        } catch (Exception e) {
            throw new RuntimeException("Failed to decode built-in private key", e);
        }
    }

    /**
     * Creates a {@link javax.crypto.Cipher} instance from a {@link javax.crypto.CipherSpi}.
     *
     * @param cipherSpi      the {@code javax.cyrpto.CipherSpi} instance
     * @param transformation the transformation cipherSpi was obtained for
     * @return a {@link javax.crypto.Cipher} instance
     * @throws Throwable in case of an error
     */
    private static Cipher getCipher(CipherSpi cipherSpi, String transformation) throws Throwable {
        /*
         * This API isn't public - usually you're expected to simply use Cipher.getInstance(). Due to the signed-jar restriction for JCE providers that is not an option, so we use one of the private constructors of Cipher.
         */
        final Class<Cipher> cipherClass = Cipher.class;
        Constructor<Cipher> cipherConstructor = cipherClass.getDeclaredConstructor(CipherSpi.class, String.class);
        cipherConstructor.setAccessible(true);
        try {
            return cipherConstructor.newInstance(cipherSpi, transformation);
        } catch (InvocationTargetException e) {
            throw e.getCause();
        }
    }

    /**
     * Get the reflection of a private and protected method.
     * <p>
     * Required since {@link java.lang.Class#getMethod(String, Class...)
     * only find public method
     *
     * @param clazz          the class to search in
     * @param name           the method name
     * @param parameterTypes the method's parameter types
     * @return the method reflection
     * @throws NoSuchMethodException
     */
    private static Method getMethod(Class<?> clazz, String name, Class<?>... parameterTypes) throws NoSuchMethodException {
        try {
            /* Try to fetch the method reflection */
            return clazz.getDeclaredMethod(name, parameterTypes);
        } catch (NoSuchMethodException e1) {
            /*
             * No such method. Search base class if there is one, otherwise complain
             */
            if (clazz.getSuperclass() != null) {
                try {
                    /* Try to fetch the method from the base class */
                    return getMethod(clazz.getSuperclass(), name, parameterTypes);
                } catch (NoSuchMethodException e2) {
                    /*
                     * We don't want the exception to indicate that the *base* class didn't contain a matching method, but rather that the subclass didn't.
                     */
                    StringBuilder s = new StringBuilder();
                    s.append(clazz.getName());
                    s.append("(");
                    boolean first = true;
                    for (Class<?> parameterType : parameterTypes) {
                        if (!first)
                            s.append(", ");
                        first = false;
                        s.append(parameterType);
                    }
                    s.append(")");

                    throw new NoSuchMethodException(s.toString());
                }
            }
            /* No base class, complain */
            throw e1;
        }
    }

    /**
     * Sets the padding of a {@link javax.crypto.CipherSpi} instance. Like {@link #getCipher(String)}, we're accessing a private API here, so me must work around the access restrictions
     *
     * @param cipherSpi the {@code javax.crypto.CipherSpi} instance
     * @param padding   the padding to set
     * @throws Throwable if {@code javax.crypto.CipherSpi#engineSetPadding} throws
     */
    private static void cipherSpiSetPadding(CipherSpi cipherSpi, String padding) throws Throwable {
        Method engineSetPadding = getMethod(cipherSpi.getClass(), "engineSetPadding", String.class);
        engineSetPadding.setAccessible(true);
        try {
            engineSetPadding.invoke(cipherSpi, padding);
        } catch (InvocationTargetException e) {
            throw e.getCause();
        }
    }

    /**
     * Sets the mode of a {@link javax.crypto.CipherSpi} instance. Like {@link #getCipher(String)}, we're accessing a private API here, so me must work around the access restrictions
     *
     * @param cipherSpi the {@link javax.crypto.CipherSpi} instance
     * @param mode      the mode to set
     * @throws Throwable if {@code javax.crypto.CipherSpi#engineSetPadding} throws
     */
    private static void cipherSpiSetMode(CipherSpi cipherSpi, String mode) throws Throwable {
        Method engineSetMode = getMethod(cipherSpi.getClass(), "engineSetMode", String.class);
        engineSetMode.setAccessible(true);
        try {
            engineSetMode.invoke(cipherSpi, mode);
        } catch (InvocationTargetException e) {
            throw e.getCause();
        }
    }

    /**
     * Returns the value attached to a provider property. Supports aliases, i.e. if there is no property named type.name but one named Alg.Alias.type.name, the value of Alg.Alias.type.name is assumed to be the <b>name</b> of the actual property.
     *
     * @param provider JCE provider
     * @param type     type (Cipher, Algorithm, ...)
     * @param name     transformation
     * @return the properties value which usually is the implementing class'es name
     */
    private static String resolveProperty(Provider provider, String type, String name) {
        if (Provider.getProperty(type + "." + name) != null)
            return Provider.getProperty(type + "." + name);
        else if (Provider.getProperty("Alg.Alias." + type + "." + name) != null)
            return resolveProperty(provider, type, Provider.getProperty("Alg.Alias." + type + "." + name));
        else
            return null;
    }
}
