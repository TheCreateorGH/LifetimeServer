#!/bin/sh
set -eu

repo_root=$(git rev-parse --show-toplevel)
git -C "$repo_root" config --local core.hooksPath "$repo_root/.githooks"
printf 'Git hooks enabled from %s/.githooks\n' "$repo_root"
