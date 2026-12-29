// SPDX-License-Identifier: AGPL-3.0-or-later
package com.ditrix.edt.mcp.server.utils.clientui;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** When the service infobase is built, reused and replaced; the Designer itself is a stand-in. */
public class ServiceInfobaseTest
{
    @Rule public final TemporaryFolder folder = new TemporaryFolder();

    private final List<String> modes = new ArrayList<>();
    private Path directory;
    private Path thickClient;
    private String text = "one";

    @Before public void prepare() throws IOException
    {
        directory = folder.getRoot().toPath().resolve("client-ui");
        thickClient = folder.newFile("1cv8.exe").toPath();
    }

    private ServiceInfobase infobase()
    {
        return new ServiceInfobase(directory, name -> (name + text).getBytes(StandardCharsets.UTF_8), (command, log) -> {
            modes.add(command.get(1));
            if ("CREATEINFOBASE".equals(command.get(1)))
            {
                Files.createDirectories(Path.of(command.get(2).substring("File=".length())));
                return;
            }
            int processor = command.indexOf("/LoadExternalDataProcessorOrReportFromFiles");
            if (processor > 0)
            {
                Path root = Path.of(command.get(processor + 1));
                assertTrue(Files.isRegularFile(root));
                assertTrue(Files.isRegularFile(root.resolveSibling("AIDA/Ext/ObjectModule.bsl")));
                Files.writeString(Path.of(command.get(processor + 2)), "built");
                return;
            }
            Path tree = Path.of(command.get(command.indexOf("/LoadConfigFromFiles") + 1));
            assertTrue(Files.isRegularFile(tree.resolve("Configuration.xml")));
            assertTrue(Files.isRegularFile(tree.resolve("Ext/ManagedApplicationModule.bsl")));
            Files.writeString(Path.of(command.get(command.indexOf("/F") + 1)).resolve("1Cv8.1CD"), "loaded");
        });
    }

    private String[] contents()
    {
        String[] names = directory.toFile().list();
        java.util.Arrays.sort(names);
        return names;
    }

    @Test public void builtOnceForAVersion() throws Exception
    {
        Path first = infobase().prepare(thickClient, "8.3.27.1");
        assertTrue(Files.isRegularFile(first.resolve("1Cv8.1CD")));
        assertEquals(first, infobase().prepare(thickClient, "8.3.27.1"));
        assertEquals(List.of("CREATEINFOBASE", "DESIGNER"), modes);
        assertArrayEquals(new String[] { first.getFileName().toString() }, contents());
    }

    @Test public void newSourcesReplaceTheInfobaseOfTheirVersionOnly() throws Exception
    {
        Path old = infobase().prepare(thickClient, "8.3.27.1");
        Path other = infobase().prepare(thickClient, "8.5.1.1");
        text = "two";
        Path fresh = infobase().prepare(thickClient, "8.3.27.1");
        assertFalse(Files.exists(old));
        assertTrue(Files.exists(other));
        assertTrue(Files.exists(fresh));
    }

    /** 1C asks the user to trust every new file, so the same sources must keep the same one. */
    @Test public void theAnonymizerIsBuiltOnceForAVersion() throws Exception
    {
        Path first = infobase().buildAnonymizer(thickClient, "8.3.27.1");
        assertEquals("built", Files.readString(first));
        assertEquals(first, infobase().buildAnonymizer(thickClient, "8.3.27.1"));
        assertEquals(List.of("CREATEINFOBASE", "DESIGNER", "DESIGNER"), modes);
        assertEquals(2, contents().length);
        text = "two";
        assertFalse(first.equals(infobase().buildAnonymizer(thickClient, "8.3.27.1")));
    }

    @Test public void aFailedBuildLeavesNothingToReuse() throws Exception
    {
        ServiceInfobase failing = new ServiceInfobase(directory, name -> new byte[0], (command, log) -> {
            throw new IOException("no licence");
        });
        assertEquals("no licence", assertThrows(IOException.class, () -> failing.prepare(thickClient, "8.3.27.1")).getMessage());
        assertEquals(0, contents().length);
    }

    @Test public void aMissingThickClientIsNamed()
    {
        Path missing = folder.getRoot().toPath().resolve("none/1cv8.exe");
        String message = assertThrows(IOException.class, () -> infobase().prepare(missing, "8.3.27.1")).getMessage();
        assertTrue(message, message.contains("thick client") && message.contains(missing.toString()));
    }

    @Test public void theBundledSourcesExistAndAreAscii() throws Exception
    {
        // Tycho runs the tests in the test project, the plain runner in the bundle.
        Path bundle = Path.of("../../bundles/com.ditrix.edt.mcp.server/testmanager");
        for (String name : List.of("Configuration.xml", "Languages/English.xml", "Ext/ManagedApplicationModule.bsl",
            "../anonymizer/AIDA.xml", "../anonymizer/AIDA/Ext/ObjectModule.bsl", "../anonymizer/AIDA/Forms/Form.xml",
            "../anonymizer/AIDA/Forms/Form/Ext/Form.xml", "../anonymizer/AIDA/Forms/Form/Ext/Form/Module.bsl"))
        {
            for (byte value : Files.readAllBytes(bundle.resolve(name)))
            {
                assertTrue(name + " must load on a platform with any interface language", value >= 0);
            }
        }
        assertTrue(Files.readString(bundle.resolveSibling("build.properties")).contains("testmanager/"));
        assertTrue(Files.readString(bundle.resolveSibling("build.properties")).contains("anonymizer/"));
    }
}
