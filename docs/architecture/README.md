# Architecture diagrams

The diagrams on otp-jenerata's project page (folio.brianlusina.com, through `.portfolio.md`) come from two tools:

- **Structure**: `otp-jenerata.c4` is a [LikeC4](https://likec4.dev) model, exported to PNG.
- **Flows**: each `*.sequence.json` is an [Archify](https://archify.si) sequence diagram whose participants and steps cite the code at a pinned commit, exported to SVG.

| Diagram | Source | File | Shows |
| --- | --- | --- | --- |
| `index` | `otp-jenerata.c4` | `docs/diagrams/index.png` | The service: JWT check and rate limit, the two routes, the use cases, the datastore port and PostgreSQL. Also the page's cover. |
| `verify` | `verify.sequence.json` | `docs/diagrams/verify.svg` | One check of a code: admission, the latest-code read, a counted miss or the conditional use, and the answers |

## Tools

- **LikeC4** runs through `npx` (pinned in the `Makefile`). Exporting PNGs needs Chromium; if Playwright can't find it, run `npx playwright install chromium`.
- **Archify** is a project-scoped agent skill, pinned in `skills-lock.json`; its files are gitignored. Run `make diagrams.tools` once to restore it into `.claude/skills/archify`. Validating and exporting SVG need no browser.

## Changing a diagram

1. Edit the source:
   - Structure: `otp-jenerata.c4`. `npx likec4@1.62.0 start docs/architecture` previews it.
   - A flow: `<name>.sequence.json`. Follow the skill's `SKILL.md`, keep `meta.repository.revision` on the commit you read, and cite the file and line behind each participant and step. `node .claude/skills/archify/bin/archify.mjs finalize sequence docs/architecture/<name>.sequence.json <scratch>/<name>.html --repo-root . --quality showcase` checks the layout in a browser and builds an interactive viewer; don't commit the HTML.
2. Run `make diagrams` to validate both kinds of source and re-export.
3. Look at the output. Anything wider than about 3,000 px is unreadable on the project page, which is 1,200 px wide.
4. Commit the source and what it changed in `docs/diagrams/`.

The Diagrams workflow runs `make diagrams.check` on pull requests. It fails when a source is invalid, a sequence cites code that no longer exists, the `.c4` model changed without a re-export, a view's PNG is missing, or a sequence's SVG differs from a fresh export.

## Updating the project page

`.portfolio.md` at the repository root is the project's page on folio.brianlusina.com. Update it in the same pull request as a change that makes it untrue, such as a change to how codes are made or checked, the limits, authentication, the HTTP responses, or how it's built and released, and set `lastReviewed` to the day you checked the whole page. The Portfolio workflow fails once `lastReviewed` is more than 6 months old. The site reads the file from `main`, and a push to `main` that changes it refreshes the page.
