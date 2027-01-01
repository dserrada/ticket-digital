package org.terra.incognita.ticketdigital.mercadona.launcher;

import picocli.CommandLine.IVersionProvider;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

/**
 * Texto de {@code --version}: versión del proyecto más la rama y el commit de git con los que
 * se compiló, para poder saber qué se está ejecutando. Los datos los escribe Gradle en
 * {@code build-info.properties} al construir (ver {@code processResources} en build.gradle).
 */
public class BuildVersionProvider implements IVersionProvider {

    private static final String RESOURCE = "/build-info.properties";

    @Override
    public String[] getVersion() throws IOException {
        Properties properties = new Properties();
        try (InputStream in = BuildVersionProvider.class.getResourceAsStream(RESOURCE)) {
            if (in == null) {
                throw new IOException("No se encuentra el recurso " + RESOURCE);
            }
            properties.load(in);
        }
        return new String[]{format(properties)};
    }

    static String format(Properties properties) {
        String text = "ticket-digital " + properties.getProperty("version");
        String commit = properties.getProperty("commit", "");
        if (commit.isEmpty()) {
            return text;
        }
        String branch = properties.getProperty("branch", "");
        String dirty = Boolean.parseBoolean(properties.getProperty("dirty")) ? ", con cambios sin commitear" : "";
        return text + " (" + (branch.isEmpty() ? "" : branch + ", ") + commit + dirty + ")";
    }
}
