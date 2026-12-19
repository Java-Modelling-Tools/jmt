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

## Version 2: templates saved from the canvas

Build and configure a model in JSIMgraph, open the template window and press **Save current model...**. In the dialog:

* **Details:** name, author, version, description and file name (lower-case letters, digits, `-`).
* **Repeated stations:** give the stations that are repeated together the same group letter. Each group becomes one
  question ("how many copies?") with a default, minimum and maximum.
* **Parameters:** tick the numbers to ask for. Offered: servers of a station, population of a closed class, mean of an
  exponential service or interarrival time. Parameters are whole numbers, so a time is only offered when its current
  mean is a whole number.

Nothing is written unless the result can be instantiated again.

A version-2 file is `<jsimgt version="2">` with `meta`, `parameters` (`int` only), `model` (a JMT archive: `sim` and
`jmodel`), `groups` and `bindings`:

```xml
<groups><group id="A" count="${n_A}"><station name="Queue 1"/></group></groups>
<bindings><bind param="p1" target="servers" station="Queue 1"/></bindings>
```

`target` is `servers` (needs `station`), `population` (needs a closed `class`) or `mean` (needs `class`; with `station`
the service time, without it the interarrival time of an open class).

### Creating a model

The template creates a **new model**; if the current one is not empty you are asked first. All station settings are
kept, positions are recomputed. A group with `count` N turns station `name` into `name 1` ... `name N`:

* connections inside a group are repeated in each copy; connections to or from outside (or another group) reach every copy;
* a routing probability towards a repeated station is divided equally among the copies; weights and fork settings are
  given to each copy;
* performance indices are repeated, blocking regions contain every copy;
* a class's reference station, and the jobs placed there initially, stay on the first copy;
* a Logger with its own file writes one file per copy (`name 1.csv`, ...); `global.csv` stays shared.

Refused: repeating Petri net stations or their neighbours; a combination fork whose number of branches would change;
nested groups.

### Logs and files

A template carries no log folder, log data, delimiters or replace/append choice. If it has a Logger station you are
asked for the log folder when the model is created (one per model). A Logger may only write `global.csv` or
`<station name>.csv`. Refused in a template: trace or replayer files, any other file or folder, performance indices with
logging switched on, parametric analysis, and classes outside JMT's engine. Simulation results are left out on saving.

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
