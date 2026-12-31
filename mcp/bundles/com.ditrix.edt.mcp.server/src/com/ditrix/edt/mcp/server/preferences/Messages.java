/**
 * MCP Server for EDT
 * Copyright (C) 2025 DitriX (https://github.com/DitriXNew)
 * Licensed under AGPL-3.0-or-later
 */

package com.ditrix.edt.mcp.server.preferences;

import org.eclipse.osgi.util.NLS;

/**
 * Messages for the MCP Server preference page (settings form). The English
 * {@code messages.properties} is the default/fallback; {@code messages_ru.properties}
 * provides the Russian translation. The locale is auto-selected by the Eclipse/EDT
 * runtime (Platform NL) - no manual locale handling.
 */
public class Messages extends NLS {
    public static String GeneralTab_AllowUiNavigation; // NOSONAR Eclipse NLS field
    public static String GeneralTab_AllowUiNavigation_Tooltip; // NOSONAR Eclipse NLS field

    private static final String BUNDLE_NAME = "com.ditrix.edt.mcp.server.preferences.messages"; //$NON-NLS-1$

    // McpServerPreferencePage
    public static String McpServerPreferencePage_Description; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String McpServerPreferencePage_TabGeneral; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String McpServerPreferencePage_TabTools; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String McpServerPreferencePage_TabProtection; // NOSONAR Eclipse NLS field
    public static String McpServerPreferencePage_TabHistory; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String McpServerPreferencePage_TabSkills; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key

    // ProtectionTab
    public static String ProtectionTab_Enabled; // NOSONAR Eclipse NLS field
    public static String ProtectionTab_Description; // NOSONAR Eclipse NLS field
    public static String ProtectionTab_Limits; // NOSONAR Eclipse NLS field
    public static String ProtectionTab_ColumnInfobase; // NOSONAR Eclipse NLS field
    public static String ProtectionTab_ColumnState; // NOSONAR Eclipse NLS field
    public static String ProtectionTab_ColumnProjects; // NOSONAR Eclipse NLS field
    public static String ProtectionTab_ColumnLocation; // NOSONAR Eclipse NLS field
    public static String ProtectionTab_StateOpen; // NOSONAR Eclipse NLS field
    public static String ProtectionTab_StateReplaced; // NOSONAR Eclipse NLS field
    public static String ProtectionTab_StateBlocked; // NOSONAR Eclipse NLS field
    public static String ProtectionTab_StateAnonymized; // NOSONAR Eclipse NLS field
    public static String ProtectionTab_Mark; // NOSONAR Eclipse NLS field
    public static String ProtectionTab_Unmark; // NOSONAR Eclipse NLS field
    public static String ProtectionTab_Loading; // NOSONAR Eclipse NLS field
    public static String ProtectionTab_Incomplete; // NOSONAR Eclipse NLS field
    public static String ProtectionTab_Empty; // NOSONAR Eclipse NLS field
    public static String ProtectionTab_MarkTitle; // NOSONAR Eclipse NLS field
    public static String ProtectionTab_MarkQuestion; // NOSONAR Eclipse NLS field
    public static String ProtectionTab_MarkConfirm; // NOSONAR Eclipse NLS field
    public static String ProtectionTab_Rules; // NOSONAR Eclipse NLS field
    public static String ProtectionTab_NoConfiguration; // NOSONAR Eclipse NLS field
    public static String ProtectionTab_Anonymize; // NOSONAR Eclipse NLS field
    public static String ProtectionTab_RulesFirst; // NOSONAR Eclipse NLS field
    public static String ProtectionTab_MarkControl; // NOSONAR Eclipse NLS field
    public static String ProtectionTab_MarkNoControl; // NOSONAR Eclipse NLS field
    public static String ProtectionTab_Collecting; // NOSONAR Eclipse NLS field
    public static String ProtectionTab_NotCollected; // NOSONAR Eclipse NLS field
    public static String AnonymizeDialog_Title; // NOSONAR Eclipse NLS field
    public static String AnonymizeDialog_Warning; // NOSONAR Eclipse NLS field
    public static String AnonymizeDialog_Location; // NOSONAR Eclipse NLS field
    public static String AnonymizeDialog_What; // NOSONAR Eclipse NLS field
    public static String AnonymizeDialog_Counting; // NOSONAR Eclipse NLS field
    public static String AnonymizeDialog_Related; // NOSONAR Eclipse NLS field
    public static String AnonymizeDialog_NotCounted; // NOSONAR Eclipse NLS field
    public static String AnonymizeDialog_How; // NOSONAR Eclipse NLS field
    public static String AnonymizeDialog_Exchange; // NOSONAR Eclipse NLS field
    public static String AnonymizeDialog_Confirm; // NOSONAR Eclipse NLS field
    public static String AnonymizeDialog_Start; // NOSONAR Eclipse NLS field
    public static String AnonymizeDialog_Stop; // NOSONAR Eclipse NLS field
    public static String AnonymizeDialog_Running; // NOSONAR Eclipse NLS field
    public static String AnonymizeDialog_Starting; // NOSONAR Eclipse NLS field
    public static String AnonymizeDialog_Changing; // NOSONAR Eclipse NLS field
    public static String AnonymizeDialog_ClearingLog; // NOSONAR Eclipse NLS field
    public static String AnonymizeDialog_Stopping; // NOSONAR Eclipse NLS field
    public static String AnonymizeDialog_Done; // NOSONAR Eclipse NLS field
    public static String AnonymizeDialog_Stopped; // NOSONAR Eclipse NLS field
    public static String AnonymizeDialog_Failed; // NOSONAR Eclipse NLS field
    public static String AnonymizeDialog_Closed; // NOSONAR Eclipse NLS field
    public static String AnonymizeDialog_LogKept; // NOSONAR Eclipse NLS field
    public static String AnonymizeDialog_Merged; // NOSONAR Eclipse NLS field
    public static String AnonymizeDialog_Missing; // NOSONAR Eclipse NLS field
    public static String RulesDialog_Title; // NOSONAR Eclipse NLS field
    public static String RulesDialog_Description; // NOSONAR Eclipse NLS field
    public static String RulesDialog_Project; // NOSONAR Eclipse NLS field
    public static String RulesDialog_Show; // NOSONAR Eclipse NLS field
    public static String RulesDialog_ShowRules; // NOSONAR Eclipse NLS field
    public static String RulesDialog_ShowRelated; // NOSONAR Eclipse NLS field
    public static String RulesDialog_ShowAll; // NOSONAR Eclipse NLS field
    public static String RulesDialog_Filter; // NOSONAR Eclipse NLS field
    public static String RulesDialog_Propose; // NOSONAR Eclipse NLS field
    public static String RulesDialog_Proposed; // NOSONAR Eclipse NLS field
    public static String RulesDialog_ColumnField; // NOSONAR Eclipse NLS field
    public static String RulesDialog_ColumnValue; // NOSONAR Eclipse NLS field
    public static String RulesDialog_ColumnNumber; // NOSONAR Eclipse NLS field
    public static String RulesDialog_ColumnLength; // NOSONAR Eclipse NLS field
    public static String RulesDialog_Records; // NOSONAR Eclipse NLS field
    public static String RulesDialog_FieldCount; // NOSONAR Eclipse NLS field
    public static String RulesDialog_ValueClear; // NOSONAR Eclipse NLS field
    public static String RulesDialog_ValueKeep; // NOSONAR Eclipse NLS field
    public static String RulesDialog_ValueDelete; // NOSONAR Eclipse NLS field
    public static String RulesDialog_Missing; // NOSONAR Eclipse NLS field
    public static String RulesDialog_Action; // NOSONAR Eclipse NLS field
    public static String RulesDialog_ActionNone; // NOSONAR Eclipse NLS field
    public static String RulesDialog_ActionTemplate; // NOSONAR Eclipse NLS field
    public static String RulesDialog_ActionClear; // NOSONAR Eclipse NLS field
    public static String RulesDialog_ActionKeep; // NOSONAR Eclipse NLS field
    public static String RulesDialog_ActionDelete; // NOSONAR Eclipse NLS field
    public static String RulesDialog_TemplateHint; // NOSONAR Eclipse NLS field
    public static String RulesDialog_Set; // NOSONAR Eclipse NLS field
    public static String RulesDialog_NoDigits; // NOSONAR Eclipse NLS field
    public static String RulesDialog_TooLong; // NOSONAR Eclipse NLS field
    public static String RulesDialog_NotARegister; // NOSONAR Eclipse NLS field
    public static String RulesDialog_Reading; // NOSONAR Eclipse NLS field
    public static String RulesDialog_NotRead; // NOSONAR Eclipse NLS field
    public static String RulesDialog_Counts; // NOSONAR Eclipse NLS field
    public static String RulesDialog_MissingCount; // NOSONAR Eclipse NLS field
    public static String RulesDialog_Unreadable; // NOSONAR Eclipse NLS field
    public static String RulesDialog_NotSaved; // NOSONAR Eclipse NLS field
    public static String RulesDialog_Discard; // NOSONAR Eclipse NLS field
    public static String RulesDialog_Subjects; // NOSONAR Eclipse NLS field
    public static String RulesDialog_NoSubjects; // NOSONAR Eclipse NLS field
    public static String RulesDialog_Number; // NOSONAR Eclipse NLS field
    public static String RulesDialog_NumberByType; // NOSONAR Eclipse NLS field
    public static String RulesDialog_NumberOwn; // NOSONAR Eclipse NLS field
    public static String SubjectsDialog_Title; // NOSONAR Eclipse NLS field
    public static String SubjectsDialog_Description; // NOSONAR Eclipse NLS field
    public static String SubjectsDialog_Filter; // NOSONAR Eclipse NLS field
    public static String SubjectsDialog_ColumnCatalog; // NOSONAR Eclipse NLS field
    public static String SubjectsDialog_ColumnTitle; // NOSONAR Eclipse NLS field
    public static String SubjectsDialog_ColumnUses; // NOSONAR Eclipse NLS field

    // GeneralTab
    public static String GeneralTab_HttpEnabled; // NOSONAR Eclipse NLS field
    public static String GeneralTab_HttpGroup; // NOSONAR Eclipse NLS field
    public static String GeneralTab_ConnectionGroup; // NOSONAR Eclipse NLS field
    public static String GeneralTab_SafetyGroup; // NOSONAR Eclipse NLS field
    public static String GeneralTab_UpdatesGroup; // NOSONAR Eclipse NLS field
    public static String GeneralTab_AdvancedGroup; // NOSONAR Eclipse NLS field
    public static String GeneralTab_StdioReady; // NOSONAR Eclipse NLS field
    public static String GeneralTab_StdioUnavailable; // NOSONAR Eclipse NLS field
    public static String GeneralTab_StdioLaunchNote; // NOSONAR Eclipse NLS field
    public static String GeneralTab_CopyStdioConfig; // NOSONAR Eclipse NLS field
    public static String GeneralTab_CopyStdioConfig_Tooltip; // NOSONAR Eclipse NLS field
    public static String GeneralTab_CopyFailedTitle; // NOSONAR Eclipse NLS field
    public static String GeneralTab_ServerPort; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String GeneralTab_AutoStart; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String GeneralTab_AllowRemote; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String GeneralTab_AuthToken; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String GeneralTab_AllowedRoots; // NOSONAR Eclipse NLS field
    public static String GeneralTab_AllowedRoots_Hint; // NOSONAR Eclipse NLS field
    public static String GeneralTab_AllowedRoots_Invalid; // NOSONAR Eclipse NLS field
    public static String GeneralTab_ChecksFolder; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String GeneralTab_Browse; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String GeneralTab_SelectChecksFolder; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String GeneralTab_PlainTextMode; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String GeneralTab_PlainTextMode_Tooltip; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String GeneralTab_DestructiveOperations; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String GeneralTab_DestructiveOperations_Tooltip; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String GeneralTab_ConsentWait;
    public static String GeneralTab_ConsentWait_Tooltip;
    public static String GeneralTab_CheckForUpdates; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String GeneralTab_CheckNow; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String GeneralTab_Checking; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String GeneralTab_NewReleaseAvailable; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String GeneralTab_UpToDate; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String GeneralTab_ServerControl; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String GeneralTab_Status; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String GeneralTab_Start; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String GeneralTab_Stop; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String GeneralTab_Restart; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String GeneralTab_Endpoint; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String GeneralTab_EndpointPending; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String GeneralTab_TokenPending; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String GeneralTab_EndpointLockedOut; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String GeneralTab_TokenNotTransportSafe; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String GeneralTab_CopyUrl; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String GeneralTab_CopyUrl_Tooltip; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String GeneralTab_CopyConfig; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String GeneralTab_CopyConfig_Tooltip; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String GeneralTab_RunningOnPort; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String GeneralTab_Stopped; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String GeneralTab_StartFailedTitle; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String GeneralTab_StartFailedMessage; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String GeneralTab_RestartFailedTitle; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String GeneralTab_RestartFailedMessage; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String GeneralTab_ConsentLevel_AskAlways; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String GeneralTab_ConsentLevel_AllowAll; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String GeneralTab_ConsentLevel_PerTool; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String GeneralTab_UpdateInterval_OnStartup; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String GeneralTab_UpdateInterval_Hourly; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String GeneralTab_UpdateInterval_Daily; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String GeneralTab_UpdateInterval_Never; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key

    // ToolsTab
    public static String ToolsTab_EnableAllTools; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String ToolsTab_AllFallback; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String ToolsTab_DisableAllTools; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String ToolsTab_NoneFallback; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String ToolsTab_Preset; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String ToolsTab_PresetTooltip; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String ToolsTab_SearchHint; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String ToolsTab_SelectHint; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String ToolsTab_Settings; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String ToolsTab_ParamTooltip; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String ToolsTab_RestoreDefaults; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String ToolsTab_AllowDestructive; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String ToolsTab_AllowDestructive_Tooltip_Enabled; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String ToolsTab_AllowDestructive_Tooltip_Disabled; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String ToolsTab_CountLabel; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String ToolsTab_ProgressiveDisclosure; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String ToolsTab_ProgressiveDisclosure_Tooltip; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String ToolsTab_ProgressiveDisclosure_EnvOverride; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key

    // HistoryTab
    public static String HistoryTab_RecordEnabled; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String HistoryTab_RecordEnabled_Tooltip; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String HistoryTab_BufferSize; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String HistoryTab_BufferSize_Tooltip; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String HistoryTab_FileLog; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String HistoryTab_FileLog_Tooltip; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String HistoryTab_LogFolder; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String HistoryTab_SelectLogFolder; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String HistoryTab_PrivacyNote; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key

    // SkillsTab
    public static String SkillsTab_Intro; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String SkillsTab_Uri; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String SkillsTab_Description; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String SkillsTab_Tools; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String SkillsTab_NoTools; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key
    public static String SkillsTab_Text; // NOSONAR Eclipse NLS field: value injected by NLS.initializeMessages, cannot be final; Eclipse NLS field name must equal its .properties key


    static {
        NLS.initializeMessages(BUNDLE_NAME, Messages.class);
    }

    private Messages() {
    }
}
