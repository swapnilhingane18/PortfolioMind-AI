# PortfolioMind AI v1.0.0

## Phase 2 · Security and reliability

- [x] Verify per-address and global POST limits and bounded retries.
- [x] Check owner access before parsing uploads and block direct chat in resume mode.
- [x] Test PDF size, page, encryption and text limits and check ingestion logs for sensitive data.
- [x] Run the offline regression suite on the isolated Phase 2 changes. 148 passed, 40 opt-in integration tests skipped.

## Phase 3 · Installation

- [x] Document the three required `.env` values and verify Compose rejects each missing value.
- [x] Build a fresh isolated stack with `docker compose -f compose.resume.yaml up --build --wait`. Verify pgvector, empty index, owner protection and browser assets without Gemini calls.
- [x] Confirm a synthetic conversation survives `down` and rebuild. Remove disposable Docker resources.
- [x] Validate existing Compose configurations, PowerShell syntax and custom port discovery. Browser launch was not exercised.
