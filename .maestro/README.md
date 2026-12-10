# Tap-through flows (Maestro)

Black-box checks: the real debug app, real Open-Meteo data, tapped like a person would.
Forecasts change daily, so these check that every screen and button works, not which
activity wins (`ActivityRankerTest` covers the ranking itself).

Run all of them with the emulator up: `scripts/ui-tests.sh` (offers to install Maestro if missing),
or one directly: `~/.maestro/bin/maestro test .maestro/search_and_rank.yaml`.
