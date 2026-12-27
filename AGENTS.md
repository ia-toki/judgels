# Judgels

Before changing code in a folder, read its `AGENTS.md` if it has one.

## Conventions

- **Domain language:** `GLOSSARY.md` defines the domain terms. Read it before naming a domain concept in code, an API or the UI.
- **API naming:** an endpoint has one name on every surface: the resource method, the Feign client method and the client API function are spelled the same. The name is a verb followed by the resource's noun, which is the resource name without its container: `ContestAnnouncementResource.getAnnouncements`, `ContestItemSubmissionResource.getLatestItemSubmissions`, `UserRoleResource.setRoles`. A resource with no container keeps its whole name: `ContestResource.getContestBySlug`.

## Testing

Run only the tests your change affects, from the folder in question:

- `judgels-client`: `yarn test <path>`, and `yarn lint`. Fix formatting with `yarn prettier --write <files>`.
- `judgels-backends`: `./gradlew :<module>:check`, which includes the integration tests. Always name the module: a bare `./gradlew check` runs every module. While working on a change, run a single class with `./gradlew :<module>:test --tests '<class>'`, or `integTest` for an integration test.
- `web`: `npm run build`, which fails on broken links.

## Verification

Before calling a code change done, verify it with the `verify` skill.
