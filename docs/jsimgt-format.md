# `.jsimgt` template format

A `.jsimgt` file describes a parametric JSIMgraph model. JMT reads it, asks the user for the parameters, lets the user
edit one prototype station per group with the normal station editors, and then generates the model on the canvas.
It is **data only**: nothing in a template is executed.

Templates live in the JSIMgraph templates folder (`<working dir>/templates/`). Examples that re-create the four old
official templates are in `jmt-jsimg-gui/src/main/resources/jsimgraph/jsimgt/examples/`.

## Structure

```xml
<jsimgt version="1">
  <meta name="Parallel" author="…" version="1.0" date="…" description="…" tooltip="…"/>
  <image>base64 PNG/JPG, optional, ≤ 256 KiB decoded</image>
  <parameters>
    <int name="n" label="Number of queue stations" default="2" min="1" max="100"/>
    <int name="osds" label="OSDs for Node" default="2" per="node"/>     <!-- one value per instance of repeat "node" -->
    <choice name="mode" label="System type" default="open"><option value="open"/><option value="closed"/></choice>
  </parameters>
  <stations>
    <station id="fork" kind="Fork" name="Fork"/>
    <repeat id="q" count="${n}" index="i"><station id="srv" kind="Server" name="Queue ${i}"/></repeat>
    <when test="${mode} = closed"> … </when>
  </stations>
  <connections>
    <connect from="fork" to="q.srv" routing="equal"/>          <!-- routing: equal | roundrobin | random -->
    <connect from="q.srv" to="fork" when="${mode} = closed"/>  <!-- optional condition on global parameters -->
  </connections>
  <editors><edit target="q.srv" label="Edit Queue"/></editors>
</jsimgt>
```

* `kind`: Source, Sink, Server, Delay, Router, Fork, Join, ClassSwitch, Logger, Scaler, Semaphore, Terminal, Place, Transition.
* Ids (stations and repeats) are unique in the file. A selector is the dotted path of enclosing repeat ids plus the station id
  (`q.srv`, `node.osd.d`); top-level stations use their id.
* Connections: a selector naming a group links every instance. When both ends share leading repeats, instances are paired
  by equal indices there; otherwise every pair is linked (fan-out, fan-in, cross product).
* Per-instance parameters (`per`) are keyed `name[i]` (nested repeats: `name[i,j]`).
* Expressions: `${name}`, `${index}` (the repeat's `index` variable, 0-based, default `i`), integers, `+ - *`, and `=` / `!=` in tests.
* Layout is automatic; the file holds no coordinates.

## Limits
At most 2000 generated stations and 20000 connections, files ≤ 1 MiB, repeat nesting ≤ 4. DOCTYPE/external entities are rejected.

## Sharing
*Templates → Community...* lists the templates published in `github.com/danieledipompeo/jmt-templates` (index over HTTPS).
Installing downloads the file, checks its SHA-256 and parses it with the same parser used for local templates before saving
it in the templates folder. *Share...* logs you in with GitHub's device flow (your browser; JMT never sees your password),
forks the repository and opens a pull request that adds or updates `templates/<name>.jsimgt`. GitHub grants JMT the
`public_repo` permission for this; the login token is kept in memory only and forgotten when JMT exits. A file name must be
lower-case letters, digits and `-`; to update a published template raise `version` in `<meta>`. Maintainers review every pull
request and CI validates it before it is published.

## Tests
`jmt-jsimg-gui/src/test/java/jsimgraph/jsimgt/` — parser, expressions, expander, layout, the four official templates, and a
canvas-level `ModelBuilderTest` (needs a display, e.g. `xvfb-run -a mvn …`).
