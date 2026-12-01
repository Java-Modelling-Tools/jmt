# Bug reporting

## How it works

JMT offers **Report a bug…** under **Help**, when a simulation or solver fails, and on an
unexpected error. In the window you:

1. describe the problem (required), and optionally the steps to reproduce and the expected behaviour;
2. look at what was collected, in the **Collected information** tab;
3. choose GitHub or email, and whether to **include the model, log and error details** (off by default);
4. preview the report and edit it;
5. confirm. Only then does JMT save the zip (if ticked) and open your browser or mail program.

The zip is offered in the system's temporary folder, which may be emptied at restart, and is readable
by you only. With GitHub, drag it onto the issue page. With email on Linux, JMT asks `xdg-email` to
attach it; some mail programs, and webmail, leave it out, so check the draft. Elsewhere, attach it yourself.

JMT itself sends nothing and holds no GitHub credentials. You need a GitHub account only to submit
the issue. The email address is for those who cannot use GitHub.

## What is collected

| Information | Without the tick | With the tick |
|---|---|---|
| Your title and text | report | report |
| JMT version, operating system, Java runtime, architecture, affected tool | report | report |
| Error message and stack trace | not sent | report |
| End of the log (number of lines is configurable) | not sent | report |
| Model, including unsaved changes | not sent | zip |
| Whole log since JMT started, JMT's `defaults.conf` | not sent | zip |

The title is proposed from the error message, so check it.

No other file is attached, no folder is scanned and no environment variable goes into a report.
(`COMPUTERNAME` or `HOSTNAME` is read only to remove the computer's name.)

## Privacy

Removed before anything is shown: home folders (written `~`), email addresses, the user and
computer names, and values that look like passwords, tokens, API keys or logins in web addresses.

Limits, so read the preview and the zip before sending:

- Inside a model, only home folders, folders named after you, email addresses, recognisable tokens
  and logins in addresses are replaced, so that it still loads.
- Other paths (another drive, a network share) can stay.
- Station and class names stay, and may appear in logs and error messages, including from other
  models opened since JMT started.
- A secret written in an unusual way may not be recognised.
- A GitHub issue is public.

Do not report security vulnerabilities this way: see [SECURITY.md](../SECURITY.md).

## Configuration

`jmt-gui/src/main/resources/jmt/framework/gui/report/report.properties`, built into the jar:

| Key | Default | Meaning |
|---|---|---|
| `github.repository` | `https://github.com/Java-Modelling-Tools/jmt` | where issues are opened |
| `github.labels` | `bug` | labels of the new issue, comma separated |
| `email` | `jmt@univaq.it` | for users without GitHub |
| `log.include` | `true` | whether reports may carry the log |
| `log.lines` | `40` | last lines of the log put into the issue text |

GitHub applies labels from a link only for people allowed to set them in the repository. The
issue template adds `bug` for everyone who uses it.

## Testing

```
xvfb-run -a mvn test -pl jmt-app -am -Dtest='Bug*Test,ScrubberTest' -Dsurefire.failIfNoSpecifiedTests=false
```

The tests use stand-ins for the browser, mail program and file chooser: nothing is sent and no
issue is created. To try it by hand, use **Help → Report a bug…** and stop at the preview, or point
`github.repository` at a test repository of your own.

## Not included

Automatic crash reporting (Sentry) is not part of this feature.

## Adding another destination

Collection (`DiagnosticCollector`), writing (`MarkdownReport`, `ReportZip`) and sending
(`ReportLinks` and `ReportDialog.Actions`) are separate, in `jmt.framework.gui.report`.
