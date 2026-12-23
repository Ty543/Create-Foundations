# Working on Create: Foundry

Use one short-lived branch per feature or fix. For parallel contributions, use a name such as `grok/traversal` or `codex/production`. Coordinate on an issue before editing shared files. Include the relevant IDs from docs/requirements.csv and list the files you expect to change in the issue.

1. Fetch origin, then branch from the latest origin/main. Leave other contributors’ working branches intact.
2. Read docs/ARCHITECTURE.md and docs/TESTING.md. Keep client rendering separate from server actions. Validate owner, target, distance, available inputs, capacity and cooldown on the server.
3. Preserve the row order of design/forms.tsv. It is used in existing saves and research masks. Coordinate changes to the packet codes in Control.java, the controller menu codes and the persistent data format.
4. For generated assets, edit the source in tools or design. Regenerate and inspect the diff. Avoid rerunning all generators in unrelated changes. Keep saves, dependency caches, other mods, account files, tokens and private logs outside Git.
5. Run the wrapper with Java 21. Test a disposable world. Push only the feature branch and open a pull request for review.

## Local verification

```sh
./gradlew build
python3 tools/audit.py build/libs/create_foundry-1.21.1-0.1.0-dev.jar
./gradlew runPackagedTests
./gradlew runPackagedTests -PwithTools -PwithFlight
```

Check that GameTest actually discovered and ran the expected tests. Describe any skipped checks and include in-game captures for rendering or input changes. Treat the supplied screenshots and logs as historical evidence. Clearly distinguish current observations from older results.

## Good independent starting points

* **Traversal** covers FORM-titan and EXTRA-17. Verify the specific physics add-on API before changing the fallback.
* **Animation** covers MOTION-legs and MOTION-grapple. Coordinate with gameplay code on state identifiers. Keep reduced-motion and distance settings usable.
* **Multiplayer** covers EXTRA-26, EXTRA-45, EXTRA-59 and EXTRA-61. Exercise consent, permissions, disconnects and recovery with two real clients.
* **Integration** covers EXTRA-57 and EXTRA-63. Check the exact pack export when available. Do not commit the pack or its credentials.
