// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Kinash Dmitry
package com.ditrix.edt.mcp.server.utils.repository;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The {@code /@} file with the whole command line of one start of the platform on an infobase, so that its password is
 * in an owner-only file and not in the list of processes. The mode stands in the file too: with the mode outside, the
 * platform shows its list of infobases instead of reading the file.
 */
public final class PlatformCommandFile implements AutoCloseable
{
    private static final int BOM = 3;

    private final Path file;

    private PlatformCommandFile(Path file)
    {
        this.file = file;
    }

    /**
     * @param mode {@code ENTERPRISE} or {@code DESIGNER}
     * @param switches the other switches in their order, with {@code null} for one without a value
     */
    public static PlatformCommandFile create(String mode, DesignerInfobase infobase, Map<String, String> switches)
        throws IOException
    {
        Path directory = DesignerBatchFiles.prepare(DesignerBatchFiles.defaultDirectory());
        return new PlatformCommandFile(DesignerBatchFiles.create(directory,
            DesignerBatchFiles.PREFIX + UUID.randomUUID() + ".params", content(mode, infobase, switches))); //$NON-NLS-1$
    }

    static byte[] content(String mode, DesignerInfobase infobase, Map<String, String> switches)
    {
        List<DesignerCommand.Parameter> parameters = new ArrayList<>(infobase.parameters());
        switches.forEach((name, value) -> {
            parameters.add(DesignerCommand.Parameter.key(name));
            if (value != null)
            {
                parameters.add(DesignerCommand.Parameter.value(value));
            }
        });
        byte[] line = DesignerCommand.parameterFile(parameters);
        byte[] start = (mode + ' ').getBytes(StandardCharsets.US_ASCII);
        byte[] result = Arrays.copyOf(line, line.length + start.length);
        System.arraycopy(start, 0, result, BOM, start.length);
        System.arraycopy(line, BOM, result, BOM + start.length, line.length - BOM);
        return result;
    }

    /** @return the command that starts the platform with this file */
    public List<String> command(Path executable)
    {
        return List.of(executable.toString(), "/@", file.toString()); //$NON-NLS-1$
    }

    @Override
    public void close()
    {
        DesignerBatchFiles.delete(file);
    }
}
