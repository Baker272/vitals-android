#!/usr/bin/env bash
# Prints "code=true" or "code=false" for the GitHub Actions output file.
# A pull request that only touches docs and templates has no code to build, so CI can skip Gradle.
# Anything else, and every push to main or manual run, is treated as code.
# Usage: scripts/ci-changed-code.sh <event-name> <repo> <pr-number>
set -euo pipefail

event="${1:?usage: ci-changed-code.sh <event-name> <repo> <pr-number>}"
repo="${2:?repo}"
pr="${3:-}"

if [[ "$event" != "pull_request" || -z "$pr" ]]; then
  echo "code=true"
  exit 0
fi

docs_only='^(docs/|\.github/PULL_REQUEST_TEMPLATE/|\.github/pull_request_template\.md$|.*\.md$)'
files="$(gh api --paginate "repos/$repo/pulls/$pr/files?per_page=100" --jq '.[].filename')"

if [[ -z "$files" ]]; then
  echo "code=true"
  exit 0
fi

if echo "$files" | grep -Evq "$docs_only"; then
  echo "code=true"
else
  echo "code=false"
fi
