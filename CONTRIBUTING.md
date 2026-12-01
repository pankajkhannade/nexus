# Contributing to Nexus

Start with **[AGENTS.md](AGENTS.md)**. That file is the handoff for engineers and coding agents: read order, setup, how to verify, current priorities, and rules.

Short version:

- The product is the Android app in `android/`, not the legacy web tree at the repo root.
- Run `./gradlew testDebugUnitTest` and `./gradlew verifyRoborazziDebug` from `android/` before a pull request. There is no CI.
- Merge to `main` with a merge commit after tests pass. Never force-push `main`.
- Every feature or fix updates README, CHANGELOG, and the relevant files under `docs/` (and PRIVACY.md if storage or sharing changed).
- Never commit secrets or spend money / send outreach without the founder's explicit yes. See the guardrails in AGENTS.md.
