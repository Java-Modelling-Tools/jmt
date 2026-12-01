---
name: Bug report
about: Report incorrect or unexpected behavior in JMT
title: "[BUG] "
labels: bug
assignees: ''
---

<!--
Tip: Help → Report a bug… in JMT fills most of this in.
This issue is public: remove names, paths, passwords and anything confidential.
Security vulnerabilities do not belong here: see SECURITY.md.
-->

## Description

A clear and concise description of what the bug is.

## Environment

- **OS**: (e.g. Ubuntu 22.04, Windows 11, macOS 14)
- **JDK version** (`java -version`):
- **Maven version** (`mvn -v`), if building from source:
- **JMT version / commit**: (installer version, `JMT-singlejar-*.jar` name, or git SHA)
- **Build/run method**: (installer, `mvn package` jar, `mvn exec:java`, IDE run, `jmt.commandline.Jmt` headless mode, etc.)
- **Affected tool**: (JSIMwiz / JSIMgraph / JMVA / JMCH / JABA / JWAT / commandline)

## Steps to reproduce

1.
2.
3.

## Expected behavior

What you expected to happen.

## Actual behavior

What actually happened. Include the full stack trace or error message if any (wrap in a code block).

```
paste stack trace / log output here
```

## Log

The last lines of `JMT/JSIM.log` in your home folder, if they help.

```
```

## Model file (if applicable)

If the bug involves a specific model, attach or paste the relevant `.jsim` / `.jmva` file. 
_GitHub does not allow direct `.jsimg` / `.jmva` uploads. Please compress your `.jsimg` / `.jmva` file into a .zip archive or rename it to `.jsimg/.jmva`.xml and drag it below_. Redact anything sensitive first.

## Additional context

Screenshots, related issues, or anything else that helps diagnose the problem.
