package org.terra.incognita.ticketdigital.mercadona.launcher;

import org.junit.jupiter.api.Test;
import picocli.CommandLine;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BuildVersionProviderTest {

    @Test
    void muestraVersionRamaYCommit() {
        assertEquals("ticket-digital 1.2.3 (develop, abc1234)",
                BuildVersionProvider.format(properties("1.2.3", "develop", "abc1234", "false")));
    }

    @Test
    void avisaSiHabiaCambiosSinCommitear() {
        assertEquals("ticket-digital 1.2.3 (develop, abc1234, con cambios sin commitear)",
                BuildVersionProvider.format(properties("1.2.3", "develop", "abc1234", "true")));
    }

    @Test
    void sinRamaMuestraSoloElCommit() {
        assertEquals("ticket-digital 1.2.3 (abc1234)",
                BuildVersionProvider.format(properties("1.2.3", "", "abc1234", "false")));
    }

    @Test
    void sinDatosDeGitMuestraSoloLaVersion() {
        assertEquals("ticket-digital 1.2.3",
                BuildVersionProvider.format(properties("1.2.3", "", "", "false")));
    }

    @Test
    void laOpcionVersionUsaLosDatosDelBuild() {
        StringWriter out = new StringWriter();

        int exitCode = new CommandLine(new Main()).setOut(new PrintWriter(out)).execute("--version");

        assertEquals(0, exitCode);
        assertTrue(out.toString().matches("(?s)ticket-digital \\d+\\.\\d+\\.\\d+.*"), out.toString());
        assertFalse(out.toString().contains("${"), "Quedan variables sin sustituir: " + out);
    }

    private static Properties properties(String version, String branch, String commit, String dirty) {
        Properties properties = new Properties();
        properties.setProperty("version", version);
        properties.setProperty("branch", branch);
        properties.setProperty("commit", commit);
        properties.setProperty("dirty", dirty);
        return properties;
    }
}
