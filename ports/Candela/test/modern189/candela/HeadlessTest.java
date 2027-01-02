package modern189.candela;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.ArrayList;
import java.util.List;

import modern189.candela.core.LightTransformer;

/** LightCheck, in the game's classes changed by the mod as Forge would. */
public final class HeadlessTest {
    private HeadlessTest() {
    }

    public static void main(String[] args) throws Exception {
        List<URL> urls = new ArrayList<>();
        for (String entry : System.getenv("CLASSPATH").split(";")) {
            urls.add(new File(entry).toURI().toURL());
        }
        final LightTransformer transformer = new LightTransformer();
        ClassLoader game = new URLClassLoader(urls.toArray(new URL[0]), HeadlessTest.class.getClassLoader()) {
            @Override
            protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
                if (!name.startsWith("net.minecraft") && !name.startsWith("modern189.")) {
                    return super.loadClass(name, resolve);
                }
                synchronized (getClassLoadingLock(name)) {
                    Class<?> known = findLoadedClass(name);
                    if (known != null) {
                        return known;
                    }
                    try (InputStream in = getResourceAsStream(name.replace('.', '/') + ".class")) {
                        if (in == null) {
                            throw new ClassNotFoundException(name);
                        }
                        ByteArrayOutputStream out = new ByteArrayOutputStream();
                        byte[] part = new byte[8192];
                        for (int n; (n = in.read(part)) > 0;) {
                            out.write(part, 0, n);
                        }
                        byte[] bytes = transformer.transform(name, name, out.toByteArray());
                        return defineClass(name, bytes, 0, bytes.length);
                    } catch (java.io.IOException e) {
                        throw new ClassNotFoundException(name, e);
                    }
                }
            }
        };
        Thread.currentThread().setContextClassLoader(game);
        game.loadClass("modern189.candela.LightCheck").getMethod("main", String[].class).invoke(null, (Object) args);
    }
}
