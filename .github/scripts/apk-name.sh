#!/bin/sh
# Prints the APK's file name: repository, version, and a fingerprint of every file that goes into the app.
# The same code always gets the same name, so a finished APK can be found again instead of built again.
version=$(sed -n 's/^versionName=//p' gradle.properties)
code=$(git ls-files --stage -- . ':(exclude).github' ':(exclude)docs' ':(top,exclude,glob)*.md' | sha256sum | cut -c1-12)
echo "${GITHUB_REPOSITORY#*/}-$version-$code.apk"
