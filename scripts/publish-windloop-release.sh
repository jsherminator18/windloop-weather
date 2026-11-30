#!/usr/bin/env bash
set -euo pipefail

: "${GH_REPO:?GitHub repository is required}"
: "${RELEASE_TAG:?Release tag is required}"
: "${RELEASE_CHANNEL:?Release channel is required}"
: "${RELEASE_ASSET:?Release APK is required}"
: "${RELEASE_VERSION:?The APK must supply a version name}"

flags=()
title="Windloop Weather $RELEASE_VERSION"

releases=$(gh api --paginate --slurp "repos/$GH_REPO/releases?per_page=100")
if [[ "$RELEASE_CHANNEL" == beta ]]; then
    if [[ ! "$RELEASE_TAG" =~ ^windloop-beta-([1-9][0-9]*)$ ]]; then
        echo "Invalid beta release tag: $RELEASE_TAG" >&2
        exit 1
    fi
    version_code=${BASH_REMATCH[1]}
    flags=(--prerelease --latest=false)
    title="Windloop Weather Beta $RELEASE_VERSION"
    beta_tags=$(jq -r '.[][] | select(.prerelease and (.draft | not)) | .tag_name' <<< "$releases")
    obsolete=()
    while IFS= read -r tag; do
        if [[ "$tag" =~ ^windloop-beta-([1-9][0-9]{0,9})$ ]]; then
            if (( BASH_REMATCH[1] > version_code )); then
                echo "A newer beta ($tag) has already been published."
                exit 0
            fi
            if (( BASH_REMATCH[1] < version_code )); then
                obsolete+=("$tag")
            fi
        elif [[ "$tag" == windloop-beta-6.2.3-1 || "$tag" == radar-preview-6.2.3-1 ]]; then
            obsolete+=("$tag")
        fi
    done <<< "$beta_tags"
fi

sha256sum "$RELEASE_ASSET" > "$RELEASE_ASSET.sha256"
existing=$(jq -c --arg tag "$RELEASE_TAG" '.[][] | select(.tag_name == $tag)' <<< "$releases")
if [[ -n "$existing" ]]; then
    # A rerun may only need to retry cleanup. Verify the existing public APK before pruning.
    checksum=$(sha256sum "$RELEASE_ASSET")
    jq -e --arg asset "$RELEASE_ASSET" --arg digest "sha256:${checksum%% *}" --arg channel "$RELEASE_CHANNEL" '
        (.draft | not) and (.prerelease == ($channel == "beta")) and
        any(.assets[]; .name == $asset and .digest == $digest)
    ' <<< "$existing" >/dev/null
else
    gh release create "$RELEASE_TAG" "$RELEASE_ASSET" "$RELEASE_ASSET.sha256" \
        --verify-tag "${flags[@]}" --title "$title" \
        --notes "Download and open \`$RELEASE_ASSET\` on Android. Updates preserve settings for installs signed with the permanent Windloop key."
fi

if [[ "$RELEASE_CHANNEL" == beta ]]; then
    for tag in "${obsolete[@]}"; do
        gh release delete "$tag" --yes
    done
fi

# Normalize the title of the original stable APK without replacing its assets or its tag.
if jq -e 'any(.[][]; .tag_name == "windloop-v60206" and .name == "Windloop Weather 60206" and
    (.draft | not) and (.prerelease | not))' <<< "$releases" >/dev/null; then
    gh release edit windloop-v60206 --title 'Windloop Weather 6.2.3'
fi
