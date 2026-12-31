// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Kinash Dmitry
package com.ditrix.edt.mcp.server.utils;

/** What a tool may tell about a failure of the platform in an infobase: its text can quote the data. */
public final class InfobaseFailureText
{
    /** Decides whether the text may be shown. */
    @FunctionalInterface
    public interface Filter
    {
        /** @return the text, or what to show in its place */
        String apply(String projectName, String applicationId, String text);
    }

    private static volatile Filter filter = (projectName, applicationId, text) -> text;

    private InfobaseFailureText()
    {
    }

    /** Sets the filter; the plugin does it once when it starts. */
    public static void install(Filter source)
    {
        filter = source;
    }

    /** @return the description of the failure as the tools may show it */
    static String describe(String projectName, String applicationId, Throwable failure)
    {
        return filter.apply(projectName, applicationId, PlatformFailures.describe(failure));
    }
}
