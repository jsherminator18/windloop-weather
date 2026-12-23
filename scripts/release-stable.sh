#!/usr/bin/env bash
set -euo pipefail

if [[ ${1:-} == --help || $# != 1 ]]; then
    printf '%s\n' 'Usage: bash scripts/release-stable.sh <version>' \
        'Tag the pushed main commit and trigger the signed stable release on GitHub.' \
        'Type the version being released, such as 6.2.7, to confirm it.'
    [[ ${1:-} == --help ]] && exit 0
    exit 2
fi

cd "$(dirname "${BASH_SOURCE[0]}")/.."
export GH_PROMPT_DISABLED=1 GIT_TERMINAL_PROMPT=0
confirmed=$1

fail() {
    printf 'Stable release stopped: %s\n' "$1" >&2
    exit 1
}

step='inspect the main checkout'
trap 'fail "could not $step"' ERR

[[ $(git branch --show-current) == main ]] || fail 'check out main first'
[[ -z $(git status --porcelain) ]] || fail 'commit or set aside working tree changes first'
commit=$(git rev-parse HEAD)
git fetch --quiet --no-tags origin refs/heads/main
[[ $(git rev-parse FETCH_HEAD) == "$commit" ]] || fail 'main must match origin before releasing'

version=$(sed -nE 's/^val windloopVersion = "([0-9]+\.[0-9]+\.[0-9]+)"$/\1/p' app/build.gradle.kts)
[[ -n $version ]] || fail 'could not read windloopVersion'
[[ $confirmed == "$version" ]] || fail "main contains version $version, not $confirmed"
latest_entry=$(sed -nE 's/^- \*\*([0-9]+\.[0-9]+\.[0-9]+)\*\*.*/\1/p' CHANGELOG.md | sed -n 1p)
[[ $latest_entry == "$version" ]] || fail "add $version to the top of CHANGELOG.md first"

step='find the next release tag'
latest_code=0
existing_code=0
remote_tags=$(git ls-remote --tags origin 'refs/tags/windloop-v*' 'refs/tags/windloop-beta-*')
# Git lists an annotated tag's target on a second line ending in ^{}.
while read -r target ref; do
    if [[ $ref =~ ^refs/tags/windloop-(v|beta-)([1-9][0-9]{0,9})(\^\{\})?$ ]]; then
        channel=${BASH_REMATCH[1]}
        code=${BASH_REMATCH[2]}
        if (( code > latest_code )); then
            latest_code=$code
        fi
        if [[ $channel == v && $target == "$commit" ]] && (( code > existing_code )); then
            existing_code=$code
        fi
    fi
done <<<"$remote_tags"
if (( existing_code != 0 )); then
    printf 'This commit already has stable tag windloop-v%s.\n' "$existing_code"
    exit 0
fi
(( latest_code >= 60205 && latest_code < 2100000000 )) || fail 'could not choose a valid version code'
tag="windloop-v$(( latest_code + 1 ))"

step='read the latest stable release'
stable_release=$(gh release view --json name,isPrerelease --jq 'select(.isPrerelease == false) | .name')
[[ $stable_release =~ ([0-9]+\.[0-9]+\.[0-9]+)$ ]] || fail 'could not read the latest stable version'
stable_version=${BASH_REMATCH[1]}
[[ $version != "$stable_version" &&
    $(printf '%s\n' "$stable_version" "$version" | sort -V | tail -n 1) == "$version" ]] ||
    fail "version $version must be above stable $stable_version"

step='read the results of the GitHub checks'
checked=
passed_commits=$(gh run list --workflow checks.yml --branch main --event push \
    --status success --limit 50 --json headSha --jq '.[].headSha')
while read -r passed; do
    # checks.yml skips documentation, so accept passing checks from before documentation-only changes.
    if [[ -n $passed ]] && git merge-base --is-ancestor "$passed" "$commit" &&
        git diff --quiet "$passed" "$commit" -- . ':(exclude,glob)**/*.md' ':(exclude)docs'; then
        checked=$passed
        break
    fi
done <<<"$passed_commits"
[[ -n $checked ]] || fail 'wait for the GitHub checks on main to pass first'

step='push the release tag'
git push --atomic origin "$commit:refs/heads/main" "$commit:refs/tags/$tag"
printf 'Pushed Windloop Weather %s (%s, %s).\n' "$version" "$tag" "${commit:0:9}"
