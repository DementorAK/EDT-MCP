// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 DitriX
package com.ditrix.edt.mcp.server.utils.clientui;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import com.ditrix.edt.mcp.server.host.Log;
import com.ditrix.edt.mcp.server.host.PluginState;
import com.ditrix.edt.mcp.server.utils.BslModuleAddress;

/**
 * The plugin's own file infobase that the test manager runs in, one for each platform version. It is built from
 * the sources in {@code testmanager/} and holds no data; the infobase under test is never touched.
 */
public final class ServiceInfobase
{
    /** The configuration sources, as the Designer's file format lays them out. */
    private static final List<String> SOURCES = List.of("Configuration.xml", "Languages/English.xml", //$NON-NLS-1$ //$NON-NLS-2$
        "Ext/" + BslModuleAddress.Kind.MANAGED_APPLICATION_MODULE.fileName()); //$NON-NLS-1$

    /** The sources of the data processor that anonymizes an infobase, under {@code anonymizer/}. */
    private static final List<String> ANONYMIZER = List.of("AIDA.xml", //$NON-NLS-1$
        "AIDA/Ext/" + BslModuleAddress.Kind.OBJECT_MODULE.fileName(), "AIDA/Forms/Form.xml", //$NON-NLS-1$ //$NON-NLS-2$
        "AIDA/Forms/Form/Ext/Form.xml", "AIDA/Forms/Form/Ext/Form/" + BslModuleAddress.Kind.MODULE.fileName()); //$NON-NLS-1$ //$NON-NLS-2$

    private static final long DESIGNER_SECONDS = 120;

    /** Reads one source by its path in the plugin. */
    @FunctionalInterface
    interface Sources
    {
        byte[] read(String name) throws IOException;
    }

    /** Runs one Designer command to its end. */
    @FunctionalInterface
    interface Designer
    {
        void run(List<String> command, Path log) throws IOException, InterruptedException;
    }

    private final Path directory;
    private final Sources sources;
    private final Designer designer;

    ServiceInfobase(Path directory, Sources sources, Designer designer)
    {
        this.directory = directory;
        this.sources = sources;
        this.designer = designer;
    }

    static ServiceInfobase inWorkspace()
    {
        return new ServiceInfobase(PluginState.current().getStateLocation().toFile().toPath().resolve("client-ui"), //$NON-NLS-1$
            ServiceInfobase::bundled, ServiceInfobase::runDesigner);
    }

    Path directory() { return directory; }

    /**
     * @param thickClient the platform executable that has the Designer
     * @param version the platform version, to keep the infobases of several versions apart
     * @return the infobase directory, created on first use
     */
    Path prepare(Path thickClient, String version) throws IOException, InterruptedException
    {
        List<byte[]> contents = new ArrayList<>();
        for (String name : SOURCES) { contents.add(sources.read("testmanager/" + name)); } //$NON-NLS-1$
        Path infobase = directory.resolve(version + "-" + digest(contents)); //$NON-NLS-1$
        if (Files.isDirectory(infobase)) { return infobase; }
        if (!Files.isRegularFile(thickClient))
        {
            throw new IOException("Platform " + version + " is installed without its thick client, which is needed once " //$NON-NLS-1$ //$NON-NLS-2$
                + "to create the plugin's service infobase: '" + thickClient + "' is missing."); //$NON-NLS-1$ //$NON-NLS-2$
        }
        Files.createDirectories(directory);
        Path work = Files.createTempDirectory(directory, "build-"); //$NON-NLS-1$
        try
        {
            Path tree = work.resolve("sources"); //$NON-NLS-1$
            write(tree, SOURCES, contents);
            Path fresh = work.resolve("infobase"); //$NON-NLS-1$
            Path log = work.resolve("designer.log"); //$NON-NLS-1$
            designer.run(List.of(thickClient.toString(), "CREATEINFOBASE", "File=" + fresh, "/DisableStartupDialogs", //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
                "/DisableStartupMessages", "/Out", log.toString()), log); //$NON-NLS-1$ //$NON-NLS-2$
            designer.run(List.of(thickClient.toString(), "DESIGNER", "/F", fresh.toString(), "/DisableStartupDialogs", //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
                "/DisableStartupMessages", "/Out", log.toString(), "/LoadConfigFromFiles", tree.toString(), //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
                "/UpdateDBCfg"), log); //$NON-NLS-1$
            // Only a finished infobase gets the name that later calls look for.
            Files.move(fresh, infobase);
            deleteOutdated(version, infobase);
            return infobase;
        }
        finally
        {
            deleteTree(work);
        }
    }

    /**
     * Builds the data processor that anonymizes an infobase. The file is kept: 1C asks the user to trust every new one.
     *
     * @param thickClient the platform executable that has the Designer
     * @param version the platform version
     * @return the {@code .epf} file
     */
    public static Path anonymizer(Path thickClient, String version) throws IOException, InterruptedException
    {
        return inWorkspace().buildAnonymizer(thickClient, version);
    }

    Path buildAnonymizer(Path thickClient, String version) throws IOException, InterruptedException
    {
        List<byte[]> contents = new ArrayList<>();
        for (String name : ANONYMIZER) { contents.add(sources.read("anonymizer/" + name)); } //$NON-NLS-1$
        Path file = directory.resolve("anonymizer-" + version + "-" + digest(contents) + ".epf"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        if (Files.isRegularFile(file)) { return file; }
        Path infobase = prepare(thickClient, version);
        Path work = Files.createTempDirectory(directory, "build-"); //$NON-NLS-1$
        try
        {
            Path tree = work.resolve("sources"); //$NON-NLS-1$
            write(tree, ANONYMIZER, contents);
            Path fresh = work.resolve("anonymizer.epf"); //$NON-NLS-1$
            Path log = work.resolve("designer.log"); //$NON-NLS-1$
            designer.run(List.of(thickClient.toString(), "DESIGNER", "/F", infobase.toString(), "/DisableStartupDialogs", //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
                "/DisableStartupMessages", "/Out", log.toString(), "/LoadExternalDataProcessorOrReportFromFiles", //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
                tree.resolve(ANONYMIZER.get(0)).toString(), fresh.toString()), log);
            Files.move(fresh, file);
            return file;
        }
        finally
        {
            deleteTree(work);
        }
    }

    private static void write(Path tree, List<String> names, List<byte[]> contents) throws IOException
    {
        for (int i = 0; i < contents.size(); i++)
        {
            Path file = tree.resolve(names.get(i));
            Files.createDirectories(file.getParent());
            Files.write(file, contents.get(i));
        }
    }

    /** Infobases that an earlier build of the plugin made for the same platform version. */
    private void deleteOutdated(String version, Path current) throws IOException
    {
        try (Stream<Path> infobases = Files.list(directory))
        {
            infobases.filter(path -> !path.equals(current) && path.getFileName().toString().startsWith(version + "-")) //$NON-NLS-1$
                .toList().forEach(ServiceInfobase::deleteTree);
        }
    }

    private static String digest(List<byte[]> contents)
    {
        try
        {
            MessageDigest sha = MessageDigest.getInstance("SHA-256"); //$NON-NLS-1$
            contents.forEach(sha::update);
            return HexFormat.of().formatHex(sha.digest(), 0, 6);
        }
        catch (NoSuchAlgorithmException e)
        {
            throw new IllegalStateException(e);
        }
    }

    private static byte[] bundled(String name) throws IOException
    {
        URL entry = PluginState.current().getBundle().getEntry(name);
        if (entry == null) { throw new IOException("This plugin build has no embedded " + name); } //$NON-NLS-1$
        try (InputStream input = entry.openStream()) { return input.readAllBytes(); }
    }

    static void runDesigner(List<String> command, Path log) throws IOException, InterruptedException
    {
        Process process = new ProcessBuilder(command).redirectOutput(ProcessBuilder.Redirect.DISCARD)
            .redirectError(ProcessBuilder.Redirect.DISCARD).start();
        try
        {
            if (!process.waitFor(DESIGNER_SECONDS, TimeUnit.SECONDS))
            {
                throw new IOException("The 1C Designer was still creating the plugin's service infobase after " //$NON-NLS-1$
                    + DESIGNER_SECONDS + " s and was stopped."); //$NON-NLS-1$
            }
        }
        finally
        {
            if (process.isAlive()) { process.destroyForcibly(); }
        }
        if (process.exitValue() != 0)
        {
            String text = Files.exists(log) ? new String(Files.readAllBytes(log), StandardCharsets.UTF_8).replace("\uFEFF", "").strip() : ""; //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            throw new IOException("The 1C Designer could not create the plugin's service infobase (exit code " //$NON-NLS-1$
                + process.exitValue() + "): " + text); //$NON-NLS-1$
        }
    }

    private static void deleteTree(Path root)
    {
        try (Stream<Path> files = Files.walk(root))
        {
            for (Path file : files.sorted(Comparator.reverseOrder()).toList()) { Files.deleteIfExists(file); }
        }
        catch (IOException e)
        {
            Log.warning("Could not delete the temporary folder " + root, e); //$NON-NLS-1$
        }
    }
}
