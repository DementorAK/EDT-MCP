# Protection of infobase data

An AI assistant that works in a running application sees what its user sees: names, phones, amounts, the event log. All of it
goes to the AI service. AIDA MCP can keep an infobase closed to the AI until you have replaced the personal data in it.

The replacement is done **once, in the infobase itself**. The AI then works with ordinary data that stays the same from one
call to the next: it creates a document for "Customer 00012" and finds it under the same name.

Protection is **off after the installation**: until you turn it on, the tools return the data of every infobase as it is.

> [!WARNING]
> Anonymization cannot be undone. Run it on a **copy** of an infobase, never on a working one.

## In short

1. Make a copy of the infobase and connect it to the project in EDT.
2. Open **Window > Preferences > AIDA MCP > Protection**, select **Protect infobase data from the AI** and tick the infobases to
   protect.
3. Press **Anonymization rules...**, mark the catalogs with people and companies, look through the draft and press **OK**.
4. Select the infobase, press **Anonymize...** and confirm.

Every new copy of real data needs step 4 again. The rules stay.

![AIDA MCP Protection tab](../img/SettingsProtection.png)

*One infobase is closed, one is an exception and open. The last one was anonymized, then other data was loaded into it, so it is
closed again.*

## What is closed

The tab lists the infobases of the open projects. An infobase you connect later is ticked at once. An infobase without a tick is
an exception: its data is always open. Only a person changes ticks and marks; no tool can.

For a ticked infobase that is not anonymized these tools refuse and tell the AI to ask you:

- forms and pictures of a running client: `get_client_ui`, `client_ui_action`, `get_client_screenshot`;
- values in the debugger: `get_variables`, `evaluate_expression`, `set_variable`;
- the event log: `get_event_log`;
- the technological log: `get_tech_log`. It holds data of every infobase of the computer, so it opens only when no infobase of
  the open projects is closed.

Window titles of the client are left out of answers, and the text of the platform about a failed database update stays in the EDT
Error Log.

Code, metadata, launches, breakpoints and updates of the infobase keep working. `get_applications` shows the state of each
infobase in `dataAccess`.

## Rules

The rules belong to a configuration and serve all its infobases. They are saved in the EDT workspace, not in the project.

AIDA MCP does not guess by names, because configurations are written in many languages. **You** mark the catalogs with people,
companies or other data to hide in **People and companies...**. The draft then follows the types:

| Where | What the draft does |
|---|---|
| Marked catalogs and the catalogs subordinate to them | Every text gets a rule, in table parts too |
| Information registers without a recorder that have a marked catalog as a dimension | Every text gets a rule |
| Texts next to a reference to a marked catalog in documents and other objects | Only listed: **Show: Related fields without a rule** |
| Everything else, such as constants, dates and numbers | Nothing |

Look through the draft, because it knows only the types:

- **Set rules for the related fields that repeat personal data**, such as a payer's name in a document. Without a rule they stay as
  they are, and the AI reads them.
- **Leave technical texts unchanged**, such as a kind of contact information or a code the application compares with.
- **Look at constants** in **Show: All text fields**, for example the name of the director.

For the selected fields the lower line of the window sets one of the actions:

| Action | Result |
|---|---|
| Text with a number | The text you give, with the number in place of the `#` characters: `Customer #####` becomes `Customer 00012` |
| Clear | An empty text |
| Leave unchanged | The field is not touched, and the draft does not propose it again |
| Delete all records of the register | For an information register that is written without documents |

**Number of** tells whose number a text takes. When it is a reference to a person, the person has the same number in the catalog
and in every register. Tax and other numbers get a text without check digits, so the application may report them as wrong.

Amounts, dates and quantities do not change.

## Anonymization

The window names the infobase in red and starts only after you confirm. Then:

1. A 1C client opens and runs an external data processor. **Nothing is added to the infobase.** The first time 1C may show a security
   warning: only you can answer it. Close all other sessions first.
2. The fields with a rule are changed. Register records that become equal are joined. The data history of the changed objects and
   the full-text search index are deleted.
3. The changes registered for exchange are cleared, unless you untick it: they may carry the original data to other infobases.
4. The Designer clears the whole event log, because it keeps the original names.

The infobase gets the mark only when all of it succeeded. After a stop or a failure a part of the data may be changed already; run it
again to finish.

**Already anonymized...** sets the mark by hand, for an infobase you have anonymized in another way. AIDA MCP cannot check your
word.

## When other data is loaded later

A fresh copy of real data loaded over an anonymized infobase would keep the mark. AIDA MCP looks for it in two ways:

- **On every read** of a file infobase it compares the start of the event log with the one saved with the mark. An older record means
  other data.
- **Before the first read of each started client** a second 1C client opens for a few seconds and compares one text of each object that
  has a rule with a number. Constants and registers take no part. An infobase marked by hand is checked this way only when its
  configuration has saved rules.

When something differs, the mark is taken away, and the tab shows **Closed: other data was loaded**.

## Limits

The **Anonymize...** button works for file and server infobases. An infobase of a standalone server cannot be anonymized here.

Protection helps against sending personal data by accident. It is not a barrier against an AI that looks for a way around:

- **It covers the tools of AIDA MCP only.** An AI with access to the command line can read the files of an infobase directly.
- **An AI that can write code and start the application can make that code save data to a file.** Protection does not look at what the code
  does.
- **The mark means "processed by your rules"**, not "holds no personal data". What has no rule stays readable: related fields,
  files and pictures, comments of documents.
- **Names of 1C users stay as they are**, and `infobase_sessions` shows them for every infobase.
- **Reading only the event log does not compare the texts.** Until a form of the client is read, other data shows only by the age of the
  log, and in a server infobase it does not show at all.
- **The call history** (`get_mcp_history`) keeps the answers it recorded while an infobase was open.

See also the [security and trust model](security.md).
