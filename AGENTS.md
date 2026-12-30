# Judgels

Before changing code in a folder, read its `AGENTS.md` if it has one.

## Conventions

- **Domain language:** `GLOSSARY.md` defines the domain terms. Read it before naming a domain concept in code, an API or the UI.
- **API naming:** an endpoint has one name on every surface: the resource method, the Feign client method and the client API function are spelled the same. The name is a verb followed by the resource's noun, which is the resource name without its container: `ContestAnnouncementResource.getAnnouncements`, `ContestItemSubmissionResource.getLatestItemSubmissions`, `UserRoleResource.setRoles`. A resource with no container keeps its whole name: `ContestResource.getContestBySlug`.
- **Identifiers:** an API param takes one type of identifier, and its name says which: `contestJid`, `username`, `problemAlias`. Callers turn a slug or username into a JID with the entity's lookup, `/slug/{slug}` or `/username/{username}`, so every entity with a slug has one.

  | Entity | Path | Query and submission bodies | JSON bodies of admin forms |
  |---|---|---|---|
  | Contest, chapter, problem set | JID | JID | Slug |
  | Course | JID | – | Slug |
  | Archive | JID | Slug | Slug |
  | User | JID | `username` | `username` |
  | Problem in a contest, chapter or problem set | `problemAlias` | `problemAlias` | Slug, when adding it |
  | Problem or lesson on its own | JID | JID | Slug |
- **Errors:** an error response has a `code`, the HTTP status, and a `message`, a sentence that tells the caller what is wrong. Most errors need nothing else, e.g. `new BadRequestException("Username 'x' already exists.")`. Add a `type` with a `JudgelsApiException` only when the client must tell the error apart, e.g. to show it below a form field, and `args` only when it also needs a value that it can't get elsewhere. The client checks `error.type` and shows `error.message`.
- **Updates:** `POST` changes only the fields that are sent, and `PUT` replaces the whole thing. In a `POST`, an empty string clears a text field, and a null is rejected, because it would read the same as a field left out. Its request body extends `PartialUpdateData`, with every field `Optional`. In the client, a form must send `''` for a cleared field, which the form library turns into `undefined`.

## Testing

Run only the tests your change affects, from the folder in question:

- `judgels-client`: `yarn test <path>`, and `yarn lint`. Fix formatting with `yarn prettier --write <files>`.
- `judgels-backends`: `./gradlew :<module>:check`, which includes the integration tests. Always name the module: a bare `./gradlew check` runs every module. While working on a change, run a single class with `./gradlew :<module>:test --tests '<class>'`, or `integTest` for an integration test.
- `web`: `npm run build`, which fails on broken links.

## Verification

Before calling a code change done, verify it with the `verify` skill.
