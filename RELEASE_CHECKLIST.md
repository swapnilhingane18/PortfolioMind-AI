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

## Phase 4 · Profile editor and widget

- [x] Save approved text and branding with the index. Test owner authorization, legacy recovery and failure handling. All 63 affected tests passed using a disposable pgvector database and no live Gemini calls.
- [x] Verify import, publish, lock, reload, editing after restart and safe text rendering in Chrome at desktop and mobile widths.
- [x] Copy the embed snippet and test settings and chat on a second local origin with mocked Gemini responses.

## Phase 5 · Project documentation

- [x] Document setup, architecture, customization, integration, privacy, troubleshooting and limitations. Check instructions against the implementation, local links and Compose configuration.
- [x] Add contribution and security guides and a proposed MIT license.
- [ ] Owner to confirm the copyright holder, year and MIT license before adoption.
- [ ] Confirm a private vulnerability reporting channel before public release.
