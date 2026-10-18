package org.dyndns.jkiddo.dmp.tools;

import java.io.File;
import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.lang.annotation.Annotation;
import java.net.URL;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

import com.google.common.base.Predicates;
import com.google.common.collect.FluentIterable;
import com.google.common.collect.ImmutableSet;


public final class ReflectionsHelper {

    private static final Logger logger = System.getLogger(ReflectionsHelper.class.getName());

    private ReflectionsHelper() throws InstantiationException {
        throw new InstantiationException("This class is not created for instantiation");
    }

    public static ImmutableSet<Class<?>> getClasses(String packageName, Class<? extends Annotation> annotation) {
        try {
            return ImmutableSet.copyOf(FluentIterable.from(getClasses(packageName)).filter(input -> input.getAnnotation(annotation) != null).filter(Predicates.notNull()));
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    /**
     * http://snippets.dzone.com/posts/show/4831 Scans all classes accessible from the context class loader which belong to the given package and subpackages.
     *
     * @param packageName The base package
     * @return The classes
     * @throws Exception
     * @throws ClassNotFoundException
     */
    private static List<Class<?>> getClasses(String packageName) throws ClassNotFoundException, IOException {
        ArrayList<Class<?>> classes = new ArrayList<>();
        ClassLoader classLoader = Thread.currentThread().getContextClassLoader();
        assert classLoader != null;
        String path = packageName.replace('.', '/');
        Enumeration<URL> resources = classLoader.getResources(path);
        while (resources.hasMoreElements()) {

            URL resource = resources.nextElement();
            String protocol = resource.getProtocol();
            if (protocol.equals("jar")) {
                classes.addAll(handleJar(resource));
            }
            if (protocol.equals("file")) {
                classes.addAll(handleFile(resource, packageName));
            }
        }
        return classes;
    }

    private static Collection<Class<?>> handleJar(URL resource) {
        Set<Class<?>> result = new HashSet<>();
        String fileName = resource.getFile();
        File file = new File(fileName.split("!")[0].replace("file:", ""));
        if (file.exists()) {
            JarFile jarFile = null;
            try {
                jarFile = new JarFile(file);
                Enumeration<JarEntry> entries = jarFile.entries();
                while (entries.hasMoreElements()) {
                    String name = entries.nextElement().getName();
                    if (name.endsWith(".class")) {
                        name = name.replace(".class", "");
                        name = name.replace("/", "."); // replace / with .
                        Class<?> clazz = Class.forName(name);
                        result.add(clazz);
                    }
                }
            } catch (Exception e) {
                throw new RuntimeException(e);
            } finally {
                try {
                    jarFile.close();
                } catch (IOException e) {
                    logger.log(Level.ERROR, e.getMessage(), e);
                }
            }
        }
        return result;
    }

    private static Collection<Class<?>> handleFile(URL resource, String packageName) throws UnsupportedEncodingException, ClassNotFoundException {
        String fileName = resource.getFile();
        String fileNameDecoded = URLDecoder.decode(fileName, StandardCharsets.UTF_8);
        File file = new File(fileNameDecoded);
        return findClasses(file, packageName);
    }

    /**
     * http://snippets.dzone.com/posts/show/4831 Recursive method used to find all classes in a given directory and subdirs.
     *
     * @param directory   The base directory
     * @param packageName The package name for classes found inside the base directory
     * @return The classes
     * @throws ClassNotFoundException
     */
    private static List<Class<?>> findClasses(File directory, String packageName) throws ClassNotFoundException {
        List<Class<?>> classes = new ArrayList<>();
        if (!directory.exists()) {
            return classes;
        }
        File[] files = directory.listFiles();
        for (File file : files) {
            String fileName = file.getName();
            if (file.isDirectory()) {
                assert !fileName.contains(".");
                classes.addAll(findClasses(file, packageName + "." + fileName));
            } else if (fileName.endsWith(".class") && !fileName.contains("$")) {
                Class<?> _class;
                try {
                    _class = Class.forName(packageName + '.' + fileName.substring(0, fileName.length() - 6));
                } catch (ExceptionInInitializerError e) {
                    // happen, for example, in classes, which depend on
                    // Spring to inject some beans, and which fail,
                    // if dependency is not fulfilled
                    _class = Class.forName(packageName + '.' + fileName.substring(0, fileName.length() - 6), false, Thread.currentThread().getContextClassLoader());
                }
                classes.add(_class);
            }
        }
        return classes;
    }
}
