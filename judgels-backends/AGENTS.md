# Judgels backends

## Layers

Packages follow the layers defined in `GLOSSARY.md` at the repo root. Imports point one way: host (`contest`, `training`) → submission → catalog → system (`user`, `profile`, `session`, `setting`) → core.

- Grading stands beside system: it imports only core, and the layers above both may import it.
- The two hosts don't import each other.
- Only two exceptions are allowed: the catalog's bundle grading uses the submission bundle DTOs, and training's problem set problems read the contest they came from.
- Core is technical, with no domain meaning. What an admin sees and manages about the site belongs to system.
- Submission code is shared by every host, so it treats `containerJid` as opaque: only the host interprets it.
- Grading code sees only the problem and the answer, never the submission, user or container.

## Naming

- Name new code by the layers, not by the deprecated archangel names, which survive mostly as table name prefixes: Jophiel (system), Sandalphon (catalog), Uriel (contest), Jerahmeel (training), Gabriel (grader) and Raphael (client). Keep a table's name when renaming its persistence model.
- Prefix a training class or DTO with `Training` only when its name would otherwise clash with a catalog, submission or grading name.

## API paths

- A path names a resource, not its layer: `/api/v4/problems`, not `/api/v4/catalog/problems`. Use `training/` only for an endpoint that spans containers, e.g. `/api/v4/training/submissions/programming`.
- A new endpoint joins its family's existing version, e.g. more course endpoints go under `/api/v2/courses`. A new family goes under `/api/v4`. Older `/api/v2` paths stay as they are, even where they break these rules.
