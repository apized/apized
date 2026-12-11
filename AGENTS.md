# Repository workflow

## Releases

Use the Gradle Release Plugin for releases from `main` or a `release-*` branch:

```sh
./gradlew release
```

The plugin requires a clean working tree. It creates and pushes the release tag,
creates the GitHub release, and commits the next `-SNAPSHOT` version. Ensure the
required GitHub credentials are available through `GITHUB_TOKEN` before running
it. Do not manually create release tags or edit release versions unless the
release workflow requires a recovery.
