// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Kinash Dmitry
package com.ditrix.edt.mcp.server.utils.anonymization;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import com._1c.g5.v8.dt.platform.services.model.FileConnectionString;
import com._1c.g5.v8.dt.platform.services.model.InfobaseReference;
import com._1c.g5.v8.dt.platform.services.model.ServerConnectionString;
import com.e1c.g5.dt.applications.IApplication;
import com.ditrix.edt.mcp.server.host.PluginState;
import com.ditrix.edt.mcp.server.utils.ConfigurationFileExportSupport;
import com.ditrix.edt.mcp.server.utils.DesignerSuspension;
import com.ditrix.edt.mcp.server.utils.ExternalProcess;
import com.ditrix.edt.mcp.server.utils.InfobaseAccessSupport;
import com.ditrix.edt.mcp.server.utils.PlatformFailures;
import com.ditrix.edt.mcp.server.utils.ProjectContext;
import com.ditrix.edt.mcp.server.utils.StandaloneServerSupport;
import com.ditrix.edt.mcp.server.utils.clientui.ServiceInfobase;
import com.ditrix.edt.mcp.server.utils.protection.AnonymizationRules;
import com.ditrix.edt.mcp.server.utils.protection.ConnectedInfobases;
import com.ditrix.edt.mcp.server.utils.protection.InfobaseAddress;
import com.ditrix.edt.mcp.server.utils.protection.InfobaseProtection;
import com.ditrix.edt.mcp.server.utils.protection.MetadataFactsReader;
import com.ditrix.edt.mcp.server.utils.repository.DesignerInfobase;
import com.ditrix.edt.mcp.server.utils.repository.PlatformCommandFile;

/**
 * Replaces the personal data of an infobase by the rules of its configuration: a 1C client runs a data processor that is
 * not kept in the infobase, then the Designer clears the event log. Only the preference page starts it; no tool does.
 */
public final class InfobaseAnonymizer
{
    /** What happens now. */
    public enum Phase
    {
        /** The client is starting; the first time 1C asks the user to trust the data processor. */
        STARTING,
        /** The data is being changed. */
        CHANGING,
        /** The event log is being cleared. */
        CLEARING_LOG
    }

    /** The phase, and for {@link Phase#CHANGING} the object in work. */
    public record Progress(Phase phase, int done, int total, String object)
    {
        static Progress of(Phase phase)
        {
            return new Progress(phase, 0, 0, ""); //$NON-NLS-1$
        }
    }

    /** How it ended. Only {@link #DONE} means that the infobase is anonymized. */
    public enum State
    {
        /** Everything the rules cover was changed and the event log is empty. */
        DONE,
        /** The user stopped it; a part of the data may be changed already. */
        STOPPED,
        /** It failed; a part of the data may be changed already. */
        FAILED,
        /** The client ended without a result: the user closed it, or did not trust the data processor. */
        CLOSED,
        /** The data is changed, but the event log still holds the old names. */
        LOG_KEPT
    }

    /**
     * The outcome.
     *
     * @param error the words of the platform, or {@code null}
     */
    public record Outcome(State state, int changed, int merged, List<String> missing,
        List<InfobaseProtection.Control> control, String error)
    {
        static Outcome failed(String error)
        {
            return new Outcome(State.FAILED, 0, 0, List.of(), List.of(), error);
        }
    }

    /** The programs of one platform. */
    private record Platform(Path thickClient, Path client, String version)
    {
        static Platform of(Path thickClient)
        {
            Path binaries = thickClient.getParent();
            Path root = binaries.getFileName().toString().equalsIgnoreCase("bin") ? binaries.getParent() : binaries; //$NON-NLS-1$
            Path thin = binaries.resolve(thickClient.getFileName().toString().replace("1cv8", "1cv8c")); //$NON-NLS-1$ //$NON-NLS-2$
            return new Platform(thickClient, Files.isRegularFile(thin) ? thin : thickClient, root.getFileName().toString());
        }
    }

    /** The infobase with the platform that opens it. */
    private record Target(Platform platform, DesignerInfobase infobase, InfobaseReference reference)
    {
        static Target of(String address) throws Exception // NOSONAR see run
        {
            ConnectedInfobases.Connection connection = ConnectedInfobases.find(address);
            if (connection == null)
            {
                throw new IOException("No open project has this infobase any more"); //$NON-NLS-1$
            }
            IApplication application = connection.application();
            InfobaseReference reference = InfobaseAccessSupport.resolveInfobaseReference(application);
            DesignerInfobase infobase = locate(application, reference);
            if (infobase == null)
            {
                throw new IOException("Only file and server infobases can be anonymized here"); //$NON-NLS-1$
            }
            String configuration = MetadataFactsReader.configurationOf(connection.project().getName());
            return new Target(Platform.of(ConfigurationFileExportSupport.resolveThickClient(
                ProjectContext.of(configuration).project(), reference).getComponent().getFile().toPath()), infobase, reference);
        }
    }

    /** How long a check may take; the first one can wait for the user's answer to the security warning of 1C. */
    private static final long CHECK_NANOS = 300_000_000_000L;

    private InfobaseAnonymizer()
    {
    }

    /**
     * Carries it out; it takes minutes, so never call this on the UI thread.
     *
     * @param address the {@link InfobaseAddress} of the infobase
     * @param rules the rules of its configuration
     * @param clearExchange whether changes registered for exchange are forgotten
     */
    public static Outcome run(String address, AnonymizationRules rules, boolean clearExchange,
        Consumer<Progress> progress, BooleanSupplier stop) throws InterruptedException
    {
        progress.accept(Progress.of(Phase.STARTING));
        try
        {
            return run(Target.of(address), rules, clearExchange, progress, stop);
        }
        catch (InterruptedException e)
        {
            throw e;
        }
        catch (Exception e) // NOSONAR the platform services throw unrelated checked exceptions
        {
            return Outcome.failed(PlatformFailures.describe(e));
        }
    }

    /**
     * Compares the control references of an anonymized infobase with their texts now, in a 1C client of its own.
     *
     * @return the full name of the first object with another text, or an empty string
     */
    public static String differs(String address, List<InfobaseProtection.Control> control) throws Exception // NOSONAR the platform services throw unrelated checked exceptions
    {
        Target target = Target.of(address);
        try (AnonymizerFolder folder = new AnonymizerFolder(parent()))
        {
            folder.write(control);
            long until = System.nanoTime() + CHECK_NANOS;
            return answer(target, folder, () -> System.nanoTime() - until > 0, AnonymizerFolder.State.CHECKED).error();
        }
    }

    /**
     * Takes one reference of each type from an infobase the user has anonymized with other means, to compare them later.
     *
     * @param rules the rules of its configuration: they tell where personal data is
     */
    public static List<InfobaseProtection.Control> collect(String address, AnonymizationRules rules, BooleanSupplier stop)
        throws Exception // NOSONAR the platform services throw unrelated checked exceptions
    {
        Target target = Target.of(address);
        try (AnonymizerFolder folder = new AnonymizerFolder(parent()))
        {
            folder.writeCollect(rules);
            return answer(target, folder, stop, AnonymizerFolder.State.COLLECTED).control();
        }
    }

    private static AnonymizerFolder.Result answer(Target target, AnonymizerFolder folder, BooleanSupplier stop,
        AnonymizerFolder.State expected) throws IOException, InterruptedException
    {
        AnonymizerFolder.Result result = execute(target, folder, step -> { }, stop);
        if (result.state() != expected)
        {
            throw new IOException(result.error() == null || result.error().isEmpty()
                ? "the 1C client ended without an answer" : result.error()); //$NON-NLS-1$
        }
        return result;
    }

    private static Path parent()
    {
        return PluginState.current().getStateLocation().toFile().toPath().resolve("anonymization"); //$NON-NLS-1$
    }

    private static DesignerInfobase locate(IApplication application, InfobaseReference reference)
        throws ReflectiveOperationException
    {
        InfobaseAccessSupport.Credentials login = InfobaseAccessSupport.readCredentials(application);
        DesignerInfobase result = null;
        if (reference != null && reference.getConnectionString() instanceof FileConnectionString file)
        {
            result = DesignerInfobase.file(Paths.get(file.getFile().trim()));
        }
        else if (reference != null && reference.getConnectionString() instanceof ServerConnectionString server)
        {
            result = DesignerInfobase.server(server.getServer(), server.getReference());
        }
        else
        {
            Path directory = StandaloneServerSupport.servedDatabaseDirOrThrow(application);
            result = directory == null ? null : DesignerInfobase.file(directory);
        }
        return result == null ? null : result.withLogin(login.userName(), login.password());
    }

    private static Outcome run(Target target, AnonymizationRules rules, boolean clearExchange,
        Consumer<Progress> progress, BooleanSupplier stop) throws Exception // NOSONAR see run
    {
        try (AnonymizerFolder folder = new AnonymizerFolder(parent()))
        {
            folder.write(rules, clearExchange);
            AnonymizerFolder.Result result = execute(target, folder, step -> progress.accept(
                new Progress(Phase.CHANGING, step.done(), step.total(), step.object())), stop);
            String error = result.error();
            State state = switch (result.state())
            {
                case DONE -> State.DONE;
                case STOPPED -> State.STOPPED;
                case FAILED, CHECKED, COLLECTED -> error.isEmpty() ? State.CLOSED : State.FAILED;
            };
            if (state == State.DONE)
            {
                progress.accept(Progress.of(Phase.CLEARING_LOG));
                try (DesignerSuspension suspension = DesignerSuspension.of(target.reference()))
                {
                    error = clearLog(target.platform(), target.infobase(), folder.directory().resolveSibling("designer.log")); //$NON-NLS-1$
                }
                state = error == null ? State.DONE : State.LOG_KEPT;
            }
            return new Outcome(state, result.changed(), result.merged(), result.missing(), result.control(), error);
        }
    }

    /** Runs the data processor with the job of the folder in a 1C client. */
    private static AnonymizerFolder.Result execute(Target target, AnonymizerFolder folder,
        Consumer<AnonymizerFolder.Progress> progress, BooleanSupplier stop) throws IOException, InterruptedException
    {
        Platform platform = target.platform();
        Map<String, String> switches = new LinkedHashMap<>();
        switches.put("/DisableStartupMessages", null); //$NON-NLS-1$
        switches.put("/Execute", ServiceInfobase.anonymizer(platform.thickClient(), platform.version()).toString()); //$NON-NLS-1$
        switches.put("/C", folder.directory().toString()); //$NON-NLS-1$
        try (PlatformCommandFile file = PlatformCommandFile.create("ENTERPRISE", target.infobase(), switches)) //$NON-NLS-1$
        {
            return folder.await(client(start(file.command(platform.client()))), progress, stop);
        }
    }

    private static Process start(List<String> command) throws IOException
    {
        return new ProcessBuilder(command).redirectOutput(ProcessBuilder.Redirect.DISCARD)
            .redirectError(ProcessBuilder.Redirect.DISCARD).start();
    }

    private static AnonymizerFolder.Client client(Process process)
    {
        return new AnonymizerFolder.Client()
        {
            @Override
            public boolean alive()
            {
                return process.isAlive();
            }

            @Override
            public void kill()
            {
                ExternalProcess.destroyTree(process);
            }
        };
    }

    /** @return what went wrong, or {@code null} */
    private static String clearLog(Platform platform, DesignerInfobase infobase, Path log)
        throws IOException, InterruptedException
    {
        Map<String, String> switches = new LinkedHashMap<>();
        switches.put("/DisableStartupMessages", null); //$NON-NLS-1$
        switches.put("/Out", log.toString()); //$NON-NLS-1$
        // Only the records before this day are deleted, and those of today must go too.
        switches.put("/ReduceEventLogSize", LocalDate.now().plusDays(1).toString()); //$NON-NLS-1$
        try (PlatformCommandFile file = PlatformCommandFile.create("DESIGNER", infobase, switches)) //$NON-NLS-1$
        {
            // Without a saved login the Designer asks the user for it, so there is no time limit here either.
            int code = start(file.command(platform.thickClient())).waitFor();
            String text = Files.exists(log)
                ? new String(Files.readAllBytes(log), StandardCharsets.UTF_8).replace("\uFEFF", "").strip() : ""; //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            return code == 0 ? null : text.isEmpty()
                ? "the Designer could not open the infobase; close every other Designer of it and repeat" : text; //$NON-NLS-1$
        }
        finally
        {
            Files.deleteIfExists(log);
        }
    }
}
