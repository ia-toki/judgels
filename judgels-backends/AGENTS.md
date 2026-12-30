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

## API integration tests

- **Success:** name a test by the verbs of its endpoints and their noun: `create_update_get_archive`. Add the case after two underscores when there are several: `get_contests__with_term_filter`.
- **Failure:** put rejected requests in their own test, `<verbs>_<noun>__bad_request`, `__not_found` or `__forbidden`, with one block for each cause. When a write is rejected, check that nothing changed. An error that shows the effect of a successful call stays in the success test, e.g. a deleted file that is no longer found.
- **Access:** test who may call an endpoint in `<verbs>_<noun>__access` with `assertAccess`, which lists both the users who may and the ones who may not, including `GUEST`. A 403 for another reason than the user's role, e.g. a contest that has ended, goes in `__forbidden`.
- **Errors:** after `assertBadRequest`, always check the message, and the `type` if there is one. Do the same after `assertNotFound` and `assertForbidden` when the message says more than the generic one.
- **Flows:** a `*FlowIntegrationTests` class follows a scenario across endpoints. Its tests are named after the scenario, and may mix successes and failures.
