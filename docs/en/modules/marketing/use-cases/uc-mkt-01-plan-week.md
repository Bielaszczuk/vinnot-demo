# UC-MKT-01 · Plan the week

| Field | Value |
|---|---|
| ID | `UC-MKT-01` |
| Module | [Social media marketing](../README.md) |
| Platforms | Web, App, Backend only |
| Actors | System, Administrator, AI provider |
| Lucidchart IDs | None |
| Requirements | [`RF-WEB-MKT-01`](../requirements.md), [`RF-WEB-MKT-02`](../requirements.md), [`RF-WEB-MKT-03`](../requirements.md), [`RF-WEB-MKT-04`](../requirements.md), [`RF-WEB-MKT-16`](../requirements.md), [`RF-WEB-MKT-17`](../requirements.md), [`RF-WEB-MKT-32`](../requirements.md), [`RF-WEB-MKT-36`](../requirements.md), [`RF-WEB-MKT-37`](../requirements.md), [`RF-APK-MKT-06`](../requirements.md) |
| Test cases | [`CP-MKT-01`](../testing.md), [`CP-MKT-02`](../testing.md), [`CP-MKT-03`](../testing.md), [`CP-MKT-04`](../testing.md), [`CP-MKT-05`](../testing.md), [`CP-MKT-06`](../testing.md), [`CP-MKT-07`](../testing.md), [`CP-MKT-32`](../testing.md), [`CP-MKT-33`](../testing.md), [`CP-MKT-67`](../testing.md), [`CP-MKT-68`](../testing.md), [`CP-MKT-81`](../testing.md), [`CP-MKT-82`](../testing.md), [`CP-MKT-85`](../testing.md) |

## Preconditions

- `app.marketing.enabled` is `true` (for the automatic run) or the person is an administrator and presses "Planificar ahora".
- The wine days and pillars are seeded (migration `V78`).

## Postconditions

- There is at most one post per Argentina date of the next 14 days (rotating posts on the free slot days and the wine days that fit), with copy in Spanish and English and the legal line of each, waiting for approval.
- The administrators received the batch notice.

## Main flow

1. Monday 09:00 Argentina time arrives or the person presses "Planificar ahora" (`POST /admin/social-posts/plan`).
2. The system computes the Tuesday, Wednesday and Thursday 12:30 slots of the next 14 days, leaving out the dates that already have a post, whatever its time.
3. It saves one draft per slot, queues the batch for its copy and answers `{created, from, to}` at once; the page says the AI is writing and refreshes the queue.
4. In the background it writes each post in neutral Spanish and English (one call writes both languages, another checks the facts of both) and notifies the administrators by email and push.

## Alternative flows

- 2a. A wine day falls inside the window: the post goes out that day at 09:30; on a slot day it takes that day's slot and no rotating post goes out that day.
- 2b. Two wine days fall on the same date: the lower priority number wins; the other is dropped.
- 2c. The same window is planned again: `created` is 0 and no notice is sent.
- 2d. A wine day falls off the slot days: it is an extra post; priority 1 always goes out, priority 2 and 3 only while its week (Monday to Sunday, existing and planned posts) has fewer than `max-posts-per-week` (4) posts.
- 2e. A post was moved to another date ([`UC-MKT-11`](uc-mkt-11-reschedule-post.md)) or was planned with other times: existing posts count by date, a rotating post moved off the slot days uses up one free slot of its week and a wine day already posted is not planned again, so planning again adds nothing to that date or week.
- 2f. Planning runs after one of today's slots has passed (for example "Plan now" at 15:00): that slot is skipped, because a post in the past could never be approved in time.
- 3a. The AI provider fails or is unavailable: the post stays `DRAFT` with `generation.error` and is retried every 30 minutes. A call the provider does not complete (an empty answer to the copy, the rewrite or the fact check) fails the attempt at once with `AI_NO_ANSWER`, without asking for a rewrite.
- 3b. The fact check fails: the copy is regenerated once, with every issue the check found, and the post is flagged `FLAGGED`.
- 3c. The provider is in mock mode: the copy is deterministic in both languages, `mock` is `true` and the check is `SKIPPED`.
- 3d. The answer lacks a language or one language breaks a limit: the copy is requested once more with the exact reason; if the rewrite is invalid too, the post stays `DRAFT` with `INVALID_POST_COPY` and is retried.
- 3e. A caption repeats the hook, a sentence of a slide or the call to action instead of going deeper: the copy is requested once more naming what it repeated (for example `es: caption repeats the text of slide 2; …`), as in 3d.
- 3f. A slide headline has more than five words: the copy is requested once more (`es: slide title "…" must be a headline of 2 to 5 words`), as in 3d; a design element the model got wrong (an unknown spot or layout, a chart that breaks its rules) is dropped and the copy is kept.
- 3g. The answer names no known carousel format, or a language breaks its format (slide count, a slide the format needs, the count in the hook of `facts`): the copy is requested once more naming what was wrong, as in 3d.

## Business rules

- One post per Argentina date; `scheduled_for` is unique.
- Pillars rotate without repeating the previous one and `APP_FEATURE` is one in every four.
- The legal line of each language is always appended by the domain, never by the model.
- The voice is a refined, technical sommelier's for a global audience (Spanish with "tú", no voseo or regional slang; no Argentina framing unless the topic is Argentine; no local time); pairings only by food category, never street or fast food.
- The caption goes deeper than the slides (the why, an example, a nuance or a practical tip) and never repeats a slide sentence, the hook or the call to action; captions the editor writes are not checked.
- Only the `APP_FEATURE` pillar names the app and the `vinnot.com/share` link.

## Diagram

```mermaid
sequenceDiagram
    participant J as Monday 09:00 or "Planificar ahora"
    participant P as PlanWeekService
    participant W as WeeklyPlanner
    participant DB as PostgreSQL
    participant B as PlannedCopyService
    participant G as SocialCopyService
    participant AI as OpenAI
    participant N as NotificationPort
    J->>P: execute(now)
    P->>DB: existing posts, wine days, pillars
    P->>W: plan(window)
    W-->>P: new slots
    P->>DB: save one DRAFT per new post
    P-->>J: {created, from, to}
    P->>B: batch, after the commit (own thread)
    loop per post still DRAFT
        B->>G: generate(id)
        G->>AI: copy
        G->>AI: fact check
        G->>DB: PENDING_APPROVAL or DRAFT with error
    end
    B->>N: SOCIAL_BATCH_READY per administrator
```

[View the full “UC-MKT-01 · Plan the week” diagram](https://images.vinnot.com/docs/diagrams/v1/en/modules-marketing-use-cases-uc-mkt-01-plan-week-b90c850d3e9e.svg)

## Code

| Layer | Location |
|---|---|
| Backend | [`WeeklyPlanner.java`](../../../../../backend/src/main/java/com/vinnot/marketing/domain/service/WeeklyPlanner.java), [`PlanWeekService.java`](../../../../../backend/src/main/java/com/vinnot/marketing/application/service/PlanWeekService.java), [`PlannedCopyService.java`](../../../../../backend/src/main/java/com/vinnot/marketing/application/service/PlannedCopyService.java), [`BackgroundSocialCopyQueue.java`](../../../../../backend/src/main/java/com/vinnot/marketing/infrastructure/async/BackgroundSocialCopyQueue.java), [`SocialCopyService.java`](../../../../../backend/src/main/java/com/vinnot/marketing/application/service/SocialCopyService.java), [`SocialBatchNoticeService.java`](../../../../../backend/src/main/java/com/vinnot/marketing/application/service/SocialBatchNoticeService.java), [`SocialPlannerScheduler.java`](../../../../../backend/src/main/java/com/vinnot/marketing/infrastructure/scheduling/SocialPlannerScheduler.java) |
| Web | `AdminSocialPostsPage` ("Planificar ahora") |
| App | `AdminSocialPostsScreen` ("Plan now"), `useAdminSocialPostsViewModel`, `adminSocialPosts.service` |

## Automated tests

- Backend: [`WeeklyPlannerTest.java`](../../../../../backend/src/test/java/com/vinnot/marketing/domain/service/WeeklyPlannerTest.java), [`CaptionRepetitionTest.java`](../../../../../backend/src/test/java/com/vinnot/marketing/domain/service/CaptionRepetitionTest.java), [`PostCopyTest.java`](../../../../../backend/src/test/java/com/vinnot/marketing/domain/model/PostCopyTest.java), [`PlanWeekServiceTest.java`](../../../../../backend/src/test/java/com/vinnot/marketing/application/service/PlanWeekServiceTest.java), [`PlannedCopyServiceTest.java`](../../../../../backend/src/test/java/com/vinnot/marketing/application/service/PlannedCopyServiceTest.java), [`BackgroundSocialCopyQueueTest.java`](../../../../../backend/src/test/java/com/vinnot/marketing/infrastructure/async/BackgroundSocialCopyQueueTest.java), [`SocialCopyServiceTest.java`](../../../../../backend/src/test/java/com/vinnot/marketing/application/service/SocialCopyServiceTest.java), [`SocialCopyParserTest.java`](../../../../../backend/src/test/java/com/vinnot/marketing/application/service/SocialCopyParserTest.java), [`SocialCopyPromptBuilderTest.java`](../../../../../backend/src/test/java/com/vinnot/marketing/application/service/SocialCopyPromptBuilderTest.java), [`MockSocialCopyTest.java`](../../../../../backend/src/test/java/com/vinnot/marketing/application/service/MockSocialCopyTest.java), [`SocialBatchNoticeServiceTest.java`](../../../../../backend/src/test/java/com/vinnot/marketing/application/service/SocialBatchNoticeServiceTest.java), [`SocialBatchReadyTemplateTest.java`](../../../../../backend/src/test/java/com/vinnot/notification/infrastructure/template/SocialBatchReadyTemplateTest.java), [`JdbcSocialPostRepositoryPostgresIntegrationTest.java`](../../../../../backend/src/test/java/com/vinnot/marketing/infrastructure/persistence/JdbcSocialPostRepositoryPostgresIntegrationTest.java), [`SocialPostAdminControllerTest.java`](../../../../../backend/src/test/java/com/vinnot/marketing/infrastructure/web/controller/SocialPostAdminControllerTest.java), [`PostCopiesTest.java`](../../../../../backend/src/test/java/com/vinnot/marketing/domain/model/PostCopiesTest.java), [`PostLanguageTest.java`](../../../../../backend/src/test/java/com/vinnot/marketing/domain/model/PostLanguageTest.java), [`CarouselFormatTest.java`](../../../../../backend/src/test/java/com/vinnot/marketing/domain/model/CarouselFormatTest.java), [`SpotKeyTest.java`](../../../../../backend/src/test/java/com/vinnot/marketing/domain/model/SpotKeyTest.java), [`MiniChartTest.java`](../../../../../backend/src/test/java/com/vinnot/marketing/domain/model/MiniChartTest.java), [`SocialBilingualMigrationPostgresIntegrationTest.java`](../../../../../backend/src/test/java/com/vinnot/marketing/infrastructure/persistence/SocialBilingualMigrationPostgresIntegrationTest.java), [`SocialPlainContentMigrationPostgresIntegrationTest.java`](../../../../../backend/src/test/java/com/vinnot/marketing/infrastructure/persistence/SocialPlainContentMigrationPostgresIntegrationTest.java), [`SocialBatchReadyPushTemplateTest.java`](../../../../../backend/src/test/java/com/vinnot/notification/infrastructure/push/SocialBatchReadyPushTemplateTest.java)
- Web: [`AdminSocialPostsPage.test.tsx`](../../../../../frontend-react/src/presentation/pages/admin/AdminSocialPostsPage.test.tsx), [`useAdminSocialPostsViewModel.test.tsx`](../../../../../frontend-react/src/presentation/pages/admin/useAdminSocialPostsViewModel.test.tsx), [`useAdminSocialPosts.test.tsx`](../../../../../frontend-react/src/presentation/hooks/queries/admin/useAdminSocialPosts.test.tsx), [`SocialPostQueue.test.tsx`](../../../../../frontend-react/src/presentation/components/features/admin/social-posts/SocialPostQueue.test.tsx), [`SocialPostChips.test.tsx`](../../../../../frontend-react/src/presentation/components/features/admin/social-posts/SocialPostChips.test.tsx), [`socialPost.test.ts`](../../../../../frontend-react/src/domain/admin/socialPost.test.ts), [`adminSocialPosts.service.test.ts`](../../../../../frontend-react/src/application/services/adminSocialPosts.service.test.ts), [`adminSocialPosts.client.test.ts`](../../../../../frontend-react/src/infrastructure/api/clients/adminSocialPosts.client.test.ts)
- App: [`AdminSocialPostsScreen.test.tsx`](../../../../../frontend-mobile/src/presentation/features/admin/AdminSocialPostsScreen.test.tsx), [`useAdminSocialPostsViewModel.test.ts`](../../../../../frontend-mobile/src/presentation/features/admin/social-posts/useAdminSocialPostsViewModel.test.ts), [`useAdminSocialPosts.test.tsx`](../../../../../frontend-mobile/src/presentation/hooks/queries/admin/useAdminSocialPosts.test.tsx), [`adminSocialPostOperations.test.ts`](../../../../../frontend-mobile/src/application/operations/adminSocialPostOperations.test.ts), [`adminSocialPosts.service.test.ts`](../../../../../frontend-mobile/src/application/services/adminSocialPosts.service.test.ts), [`adminSocialPosts.client.test.ts`](../../../../../frontend-mobile/src/infrastructure/api/clients/adminSocialPosts.client.test.ts)
