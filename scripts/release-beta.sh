#!/usr/bin/env bash
set -euo pipefail

if [[ ${1:-} == --help && $# == 1 ]]; then
    printf '%s\n' 'Usage: bash scripts/release-beta.sh' \
        'Push a clean, committed beta checkout and trigger the signed beta release on GitHub.'
    exit 0
fi
if (( $# != 0 )); then
    printf '%s\n' 'Usage: bash scripts/release-beta.sh' >&2
    exit 2
fi

cd "$(dirname "${BASH_SOURCE[0]}")/.."
mkdir -p build/release-logs
log_file=$(mktemp "$PWD/build/release-logs/beta.XXXXXXXX.log")
exec 3>&1 >>"$log_file" 2>&1

fail() {
    printf 'Beta release stopped: %s\nFull log: %s\n' "$1" "$log_file" >&3
    exit 1
}

export GH_PROMPT_DISABLED=1 GIT_TERMINAL_PROMPT=0
step='inspect the beta checkout'
trap 'fail "could not $step"' ERR

[[ $(git branch --show-current) == beta ]] || fail 'check out beta first'
status=$(git status --porcelain)
if [[ -n $status ]]; then
    printf '%s\n' "$status"
    fail 'commit or set aside working tree changes first'
fi

origin=$(git remote get-url --push origin)
case "$origin" in
    https://github.com/*) repo=${origin#https://github.com/} ;;
    git@github.com:*) repo=${origin#git@github.com:} ;;
    ssh://git@github.com/*) repo=${origin#ssh://git@github.com/} ;;
    *) fail 'origin must point to a GitHub repository' ;;
esac
repo=${repo%.git}
[[ $repo =~ ^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$ ]] || fail 'could not identify the GitHub repository'

step='read the latest stable release'
stable_release=$(gh release view --repo "$repo" --json name,isPrerelease \
    --jq 'select(.isPrerelease == false) | .name')
printf 'Latest stable release: %s\n' "$stable_release"
[[ $stable_release =~ ([0-9]+\.[0-9]+\.[0-9]+)$ ]] || fail 'could not read the latest stable version'
stable_version=${BASH_REMATCH[1]}
version=$(sed -nE 's/^val windloopVersion = "([0-9]+\.[0-9]+\.[0-9]+)"$/\1/p' app/build.gradle.kts)
[[ -n $version && $version != "$stable_version" &&
    $(printf '%s\n' "$stable_version" "$version" | sort -V | tail -n 1) == "$version" ]] ||
    fail "set windloopVersion above stable $stable_version"
first_code=$(awk -F '"' -v version="$version" '
    $2 == version && $3 ~ /^ to [0-9]+,?$/ {
        gsub(/[^0-9]/, "", $3)
        print $3
    }
' app/build.gradle.kts)
[[ $first_code =~ ^[1-9][0-9]{0,9}$ ]] && (( first_code >= 60205 && first_code <= 2100000000 )) ||
    fail "set a valid firstBetaCodeByVersion entry for $version"

step='verify beta and find the next release tag'
commit=$(git rev-parse HEAD)
git fetch --no-tags "$origin" refs/heads/beta
git merge-base --is-ancestor FETCH_HEAD "$commit" || fail 'update beta from origin before releasing'
remote_tags=$(git ls-remote --tags "$origin" 'refs/tags/windloop-beta-*')
printf '%s\n' "$remote_tags"
latest_code=0
existing_code=0
# Git lists an annotated tag's target on a second line ending in ^{}.
while read -r target ref; do
    if [[ $ref =~ ^refs/tags/windloop-beta-([1-9][0-9]{0,9})(\^\{\})?$ ]]; then
        code=${BASH_REMATCH[1]}
        if (( code > latest_code )); then
            latest_code=$code
        fi
        if [[ $target == "$commit" ]] && (( code > existing_code )); then
            existing_code=$code
        fi
    fi
done <<<"$remote_tags"

if (( existing_code != 0 )); then
    tag="windloop-beta-$existing_code"
    summary="Commit ${commit:0:9} already has beta tag $tag."
else
    code=$(( latest_code + 1 ))
    if (( code < first_code )); then
        code=$first_code
    fi
    (( code <= 2100000000 )) || fail 'the next beta code exceeds the Android version code limit'
    tag="windloop-beta-$code"
    version_name="$version-beta.$((code - first_code + 1))"
    printf 'Preparing %s from %s\n' "$version_name" "$commit"

    step='read the results of the GitHub checks'
    checked=
    passed_commits=$(gh run list --repo "$repo" --workflow checks.yml --branch beta --event push \
        --status success --limit 50 --json headSha --jq '.[].headSha')
    while read -r passed; do
        # checks.yml skips documentation, so accept passing checks from before documentation-only changes.
        if [[ -n $passed ]] && git merge-base --is-ancestor "$passed" "$commit" &&
            git diff --quiet "$passed" "$commit" -- . ':(exclude,glob)**/*.md' ':(exclude)docs'; then
            checked=$passed
            break
        fi
    done <<<"$passed_commits"
    [[ -n $checked ]] || fail 'push beta and wait for its GitHub checks to pass first'
    printf 'Checks passed for %s\n' "$checked"

    step='push beta and its release tag'
    [[ $(git branch --show-current) == beta && $(git rev-parse HEAD) == "$commit" &&
        -z $(git status --porcelain) ]] || fail 'the beta checkout changed while preparing the release'
    git push --atomic origin "$commit:refs/heads/beta" "$commit:refs/tags/$tag"
    summary="Pushed $version_name ($tag, ${commit:0:9}). GitHub Actions checks formatting, runs unit tests, and builds the Standard APK before publishing."
fi

actions_url=$(gh run list --repo "$repo" --workflow release.yml --branch "$tag" \
    --event push --commit "$commit" --limit 1 --json url --jq '.[0].url // empty') || actions_url=
actions_url=${actions_url:-https://github.com/$repo/actions/workflows/release.yml?query=branch%3A$tag}
printf '%s\nActions: %s\nFull log: %s\n' "$summary" "$actions_url" "$log_file" >&3
