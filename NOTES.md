# Take-Home Notes

## What I changed and why

- Added `campaign.per_user_redemption_limit` as `INT NOT NULL DEFAULT 2`. Existing campaign inserts omit the column and therefore receive the required default.
- Mapped the new column to `Campaign.perUserRedemptionLimit`.
- Added `RedemptionRepository.countByCampaignIdAndUserId(...)` so the limit is scoped to one user and one campaign.
- Added the limit check in `VoucherService.redeem(...)` after the existing campaign status and stock checks, but before any `save()` call. A user at the limit receives `User redemption limit reached`.
- Expanded `VoucherServiceTest` to cover the first and second successful redemption, the rejected third redemption, the seeded user already at the limit, redemption in another campaign, and the guarantee that a rejected request does not change voucher status, stock, or redemption count.
- Mocked `AuditClient` in tests and reset the Spring context before each test to keep tests isolated from the external audit endpoint and each other.
- Removed the hard-coded audit URL and API key before publishing the repository. They are now supplied through `AUDIT_URL` and `AUDIT_API_KEY`; local development defaults to a localhost URL and an empty key.

This is intentionally a small change matching the exercise. Redemption rows are used as the source of truth for how many vouchers a user has redeemed in a campaign. This means the two seeded redemption rows for `user-99`, including the historical row whose voucher is now `VOID`, both count toward the limit.

## What I noticed but deliberately did not change

- The count-then-write flow is not safe against concurrent requests across multiple service instances. Two requests can observe the same count and both proceed. I did not add transactions, database locking, or a distributed lock because that would broaden this time-boxed feature beyond the guide.
- Campaign stock and voucher state also use read-then-write updates, so they have related multi-instance race conditions.
- Campaign stats performs repeated redemption lookups and has an N+1 query pattern. It is unrelated to enforcing the redemption limit.
- Audit delivery remains synchronous and failures are only logged. Tests mock the client; changing delivery semantics is outside this feature.
- I did not add campaign management endpoints, UI, or change the stats response.

## What I would do with another day

- Define the exact concurrency guarantee, then make redemption atomic with a transaction and database-supported locking or constraints.
- Add concurrent integration tests that exercise multiple requests for the same user, voucher, and campaign.
- Replace repeated stats lookups with aggregate queries and measure the query count.
- Store production audit credentials in a managed secret store, add configuration validation and timeouts, and decide on retry or asynchronous delivery behavior.
- Add production-style schema migrations instead of relying on startup `schema.sql` recreation.

## Reflections

### What did I get wrong first, and how did I notice?

I first concluded that Java was unavailable because `java` and `gradle` were not on the current terminal's `PATH`. The Gradle daemon log showed that a Temurin JDK 17 installation had recently been used from a project-specific tools directory. Running the wrapper with that `JAVA_HOME` outside the restricted sandbox produced a successful baseline build, correcting the initial diagnosis.

### Which AI suggestion did I reject, and why?

I rejected expanding the implementation to solve the multi-instance concurrency problem with distributed locking. The issue is real, but the guide explicitly asks for the smallest per-user limit change and says not to add distributed locking or a large refactor. I documented the limitation instead of implying it was solved.

### What took me longest?

Environment verification took the longest: locating the project-specific JDK, running a fresh Gradle test after each small change, and working around another process repeatedly occupying port 8080 during manual API verification.

## Verification performed

- Baseline `gradlew.bat test`: passed before business-code changes.
- Fresh full `gradlew.bat test` after the final test changes: passed with 8 tests.
- Manual API verification used the current workspace build on temporary port 8081 because port 8080 was repeatedly occupied by another process:
  - `RAYA-0001` for `demo-user`: `OK`, remaining stock 99.
  - `RAYA-0002` for `demo-user`: `OK`, remaining stock 98.
  - `RAYA-0003` for `demo-user`: `FAILED`, message `User redemption limit reached`.
- The application source configuration remains on port 8080; only the verification command used a temporary runtime override.

## Delivery notes

- The raw Codex task was exported through the Codex UI as `ai-conversation-log.md` without editing or reconstructing it.
- Repository publication is handled after the local history and sensitive-content scan are verified.
- Confirm whether the recruiter still requires the screen recording listed in `BRIEF.md`; it was not produced as part of this guide execution.
