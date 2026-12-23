#!/usr/bin/env bash
set -euo pipefail

: "${GH_REPO:?GitHub repository is required}"
: "${RELEASE_TAG:?Release tag is required}"
: "${RELEASE_CHANNEL:?Release channel is required}"
: "${RELEASE_ASSET:?Release APK is required}"
: "${RELEASE_APP_LABEL:?The APK must supply its app label}"
: "${RELEASE_VERSION:?The APK must supply a version name}"

flags=()
title="$RELEASE_APP_LABEL $RELEASE_VERSION"

releases=$(gh api --paginate --slurp "repos/$GH_REPO/releases?per_page=100")
if [[ "$RELEASE_CHANNEL" == beta ]]; then
    if [[ ! "$RELEASE_TAG" =~ ^windloop-beta-([1-9][0-9]*)$ ]]; then
        echo "Invalid beta release tag: $RELEASE_TAG" >&2
        exit 1
    fi
    version_code=${BASH_REMATCH[1]}
    flags=(--prerelease --latest=false)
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
        --notes "Download \`$RELEASE_ASSET\` from Assets."
fi

if [[ "$RELEASE_CHANNEL" == beta ]]; then
    for tag in "${obsolete[@]}"; do
        gh release delete "$tag" --yes
    done
fi
