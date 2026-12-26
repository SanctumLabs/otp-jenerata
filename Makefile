# Make targets for this repository. Gradle (./gradlew) builds, tests and runs the service; this file only
# holds the architecture diagram targets behind the project page (.portfolio.md).

## Architecture diagrams (docs/architecture -> docs/diagrams)

LIKEC4 = npx -y likec4@1.62.0
DIAGRAM_SOURCES = docs/architecture
DIAGRAM_HASH = docs/diagrams/SOURCES.sha256

# Archify draws the request flows (docs/architecture/*.sequence.json). The skill is listed in skills-lock.json and
# kept out of git; `make diagrams.tools` restores it.
SKILLS = npx -y skills@1.12.2
ARCHIFY = node .claude/skills/archify/bin/archify.mjs
SEQUENCES = $(wildcard $(DIAGRAM_SOURCES)/*.sequence.json)

.PHONY: diagrams.tools
diagrams.tools: ## Restore the Archify skill pinned in skills-lock.json
	$(SKILLS) install --frozen-lockfile --agent claude-code --copy --no-telemetry

.PHONY: diagrams
diagrams: ## Export the LikeC4 views to PNGs and the Archify sequences to SVGs in docs/diagrams
	$(LIKEC4) validate $(DIAGRAM_SOURCES)
	$(LIKEC4) export png $(DIAGRAM_SOURCES) -o docs/diagrams --flat
	@hash=$$(cat $(DIAGRAM_SOURCES)/*.c4 | shasum -a 256 | cut -d' ' -f1) && test -n "$$hash" \
		&& echo "$$hash" > $(DIAGRAM_HASH) \
		|| { echo "could not hash $(DIAGRAM_SOURCES)/*.c4; is shasum installed?"; exit 1; }
	@for f in $(SEQUENCES); do \
		name=$$(basename $$f .sequence.json); \
		$(ARCHIFY) validate sequence $$f --quality showcase --repo-root . \
			&& $(ARCHIFY) export-svg sequence $$f docs/diagrams/$$name.svg --theme light --repo-root . \
			|| exit 1; \
	done

.PHONY: diagrams.check
diagrams.check: ## Fail if a diagram source is invalid or changed since docs/diagrams was exported
	$(LIKEC4) validate $(DIAGRAM_SOURCES)
	@test "$$(cat $(DIAGRAM_SOURCES)/*.c4 | shasum -a 256 | cut -d' ' -f1)" = "$$(cat $(DIAGRAM_HASH))" \
		|| (echo "docs/architecture changed since docs/diagrams was exported; run 'make diagrams' and commit the result" && exit 1)
	@for view in $$(sed -nE 's/^[[:space:]]*view[[:space:]]+([A-Za-z0-9_]+).*/\1/p' $(DIAGRAM_SOURCES)/*.c4); do \
		test -f docs/diagrams/$$view.png \
			|| { echo "docs/diagrams/$$view.png is missing; run 'make diagrams' and commit the result"; exit 1; }; \
	done
	@tmp=$$(mktemp -d); for f in $(SEQUENCES); do \
		name=$$(basename $$f .sequence.json); \
		$(ARCHIFY) validate sequence $$f --quality showcase --repo-root . || exit 1; \
		$(ARCHIFY) export-svg sequence $$f $$tmp/$$name.svg --theme light --repo-root . > /dev/null || exit 1; \
		cmp -s $$tmp/$$name.svg docs/diagrams/$$name.svg \
			|| { echo "$$f changed since docs/diagrams/$$name.svg was exported; run 'make diagrams' and commit the result"; exit 1; }; \
	done
