# AGENTS.md

Windloop Weather is an Android fork of [Breezy Weather](https://github.com/breezy-weather/breezy-weather).

## Working with the owner

- Use plain language and explain technical terms the first time you use them.
- When a choice affects users, cost, or how the app behaves, explain the options briefly, recommend one, and ask. Make routine technical choices yourself.
- If a request seems risky or there's a simpler way, say so before starting.
- Finish with a short summary: what changed for users, whether the checks passed, what to try on a phone, and anything left undone or uncertain.
- Avoid wasting tokens. Don't poll, repeat work, or read large files and logs in full when a search will do.

## Project map

Main code is in `app/src/main/kotlin/org/breezyweather/`.

- `ui/radar/`: radar map and playback
- `ui/main/`: home screen
- `ui/details/`: forecast detail pages
- `ui/settings/`: settings screens
- `remoteviews/`: home screen widgets
- `sources/`: weather providers
- `background/weather/`: background weather refresh
- `background/updater/`: in-app updates

Elsewhere:

- `ui-weather-view/`: animated weather backgrounds
- `data/src/main/sqldelight/`: database. For schema changes, add a new numbered migration. Never edit a released one.
- `app/src/res_windloop*`: Windloop branding
- `scripts/android.sh`: installs the Android tools and runs Gradle on x86_64 Linux
- `.github/workflows/checks.yml`: checks every push. It never publishes.
- `.github/workflows/release.yml`: builds and publishes **every** release. Edit it carefully.
- `docs/`: how features are meant to behave, such as `RADAR.md`, `HOMEPAGE.md`, `UPDATES.md`, and `SETTINGS.md`. When you change a feature, update its page.

Guides: [build and release](docs/BUILD_AND_RELEASE.md), [adding a weather source](CONTRIBUTING.md#add-a-weather-source).

## Branches and pushing

- Use `beta` for development and `main` for stable releases. Merge into `main`, create release tags, or publish releases only when explicitly requested.
- Batch changes instead of pushing each one, so GitHub runs the checks once per batch. Commit each finished change locally, and tell the owner what is waiting to be pushed.
- Push the batch to `beta` when the owner says it is ready, asks for a push or a release, or is done for now. You don't need to ask again. Pushing does not publish anything.
- Unpushed commits are lost if a cloud session ends, so remind the owner about them before a long break.
- Ask first before changing the database schema, app IDs, signing, or the release workflow, or before removing a feature.
- If your session uses its own branch, push there and wait for the checks to pass, then merge into `beta`. If you can't, share the branch and say clearly that the work is not on `beta` yet.
- Never force-push `beta` or `main`.
- When merging `beta` into `main`, keep `main`'s version of `AGENTS.md`. It is intentionally a short pointer to this file.
- Keep Stable and Beta installable side by side. Preserve app IDs, branding, versioning, signing, release workflows, in-app updates, and existing user data.

## Checks

- Before pushing, run the local checks that do not compile the app: `git diff --check`, `bash scripts/android.sh spotlessCheck`, and `bash -n` on changed shell scripts. Review the full diff.
- Compile locally only when asked. GitHub checks formatting, compiles the Standard (`basic`) debug app, and runs unit tests on every push. It skips pushes that only change Markdown files or `docs/`.
- After pushing, wait for the checks with a single quiet command, in the background if your tool supports it: `gh run watch <run-id> --exit-status --interval 30 > /dev/null`. Find the run ID with `gh run list --workflow checks.yml --commit <full-sha>`. Don't check the status repeatedly.
- If a run fails, read only the failed output with `gh run view <run-id> --log-failed`. Fix failures your change caused and report the others.
- When you fix a bug or change logic, such as calculations, formatting, or data handling, add or update a unit test where practical. Skip tests for purely visual changes.
- Never delete, skip, or loosen a test or check just to make it pass. If one seems wrong, explain why and ask.
- Don't claim that visual changes, animations, or widgets work because the checks passed. Say what to try on a phone.
- To run the unit tests locally when asked, use `bash scripts/android.sh :app:testBasicDebugUnitTest :maps-utils:testDebugUnitTest :weather-unit:testDebugUnitTest`.
- Report any checks you could not run.

## Releases

- To publish a beta, push to `beta`, wait for the checks to pass, then run `bash scripts/release-beta.sh`. Claude cloud sessions can't push tags, so when the owner asks for a beta, start the same release with `gh workflow run publish-beta.yml --ref main` instead. If that is refused, ask the owner to use **Actions → Publish beta** on GitHub. Don't create beta tags by hand. If the script stops, report the reason instead of working around it.
- Before the first beta of a new version, update `windloopVersion` and add its first build number to `firstBetaCodeByVersion` in `app/build.gradle.kts`.
- To publish a stable release:
  1. Add the version to the top of `CHANGELOG.md` on `beta`, push, and wait for the checks if any run.
  2. Merge `beta` into `main`, push, and wait for the checks on `main` to pass.
  3. Run `bash scripts/release-stable.sh <version>` from `main`. In a Claude cloud session, when the owner asks for that stable release, run `gh workflow run publish-stable.yml --ref main -f version=<version>` instead. If that is refused, ask the owner to use **Actions → Publish stable** on GitHub. Don't create stable tags by hand.
- After starting a release or manual build, share the run link and stop. Don't poll or wait for it, because that wastes tokens. GitHub reports failures by email.

## Upstream sync

- Merge upstream only when asked. Use the latest stable Breezy Weather release tag unless told otherwise, and follow [Bring in upstream updates](docs/BUILD_AND_RELEASE.md#bring-in-upstream-updates).
- Merge the tag with its history intact. Don't squash or copy changes over by hand.
- Database migrations 26 and later belong to Windloop. If upstream adds one with a number Windloop already uses, keep Windloop's file and give upstream's the next free number. Check that the result works for both new installs and existing users.
- If upstream changes a file Windloop deleted, keep it deleted unless it is needed again.
- Preserve Windloop's behavior for radar providers, forecasts and charts, animated backgrounds, widgets, global provider defaults and per-location overrides, and refresh and caching. If upstream conflicts with one of these, ask before choosing.
- Afterward, summarize what upstream changed, which conflicts you resolved, and what to try on a phone.

## Privacy

This repository is public, including its commit messages and history. Keep personal information, credentials, API secrets, and signing keys out of all of it.

Use `jsherminator18 <42545889+jsherminator18@users.noreply.github.com>` as both the author and committer for every new Windloop Weather commit, including commits made by AI agents. Set the identity in each checkout with these repository-local settings.

```sh
git config --local user.name jsherminator18
git config --local user.email 42545889+jsherminator18@users.noreply.github.com
git config --local commit.gpgsign false
```

Signing is off because Claude cloud sessions sign with Claude's own key, which doesn't match this identity. The owner chose this, so don't switch commits back to a Claude identity.

Don't add AI attribution to commit messages or pull request descriptions, even if your tool does so by default. Leave out `Co-Authored-By` lines for AI tools, "Generated with" lines, and links to AI chats such as `Claude-Session`. Keep `Co-Authored-By` lines for people.

Before creating any commit, including a merge commit or an amend, run `git var GIT_AUTHOR_IDENT` and `git var GIT_COMMITTER_IDENT`. Check that both report the exact name and email above. If either differs, correct the settings or overrides and verify both again before committing.

Before pushing, run `git log --format='%h %an <%ae> | %cn <%ce>' @{upstream}..HEAD`. If the branch has no upstream, use `origin/beta..HEAD`. Verify the author and committer on every new Windloop Weather commit. If either identity differs, fix the unpushed commits before pushing. Commits merged from Breezy Weather keep their original authors and committers.
