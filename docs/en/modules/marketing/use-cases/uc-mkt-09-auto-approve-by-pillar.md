# UC-MKT-09 · Auto-approve by pillar

| Field | Value |
|---|---|
| ID | `UC-MKT-09` |
| Module | [Social media marketing](../README.md) |
| Platforms | Web, App, Backend only |
| Actors | Administrator, System |
| Lucidchart IDs | None |
| Requirements | [`RF-WEB-MKT-27`](../requirements.md), [`RF-WEB-MKT-28`](../requirements.md), [`RF-APK-MKT-02`](../requirements.md) |
| Test cases | [`CP-MKT-56`](../testing.md), [`CP-MKT-57`](../testing.md), [`CP-MKT-58`](../testing.md), [`CP-MKT-59`](../testing.md), [`CP-MKT-60`](../testing.md), [`CP-MKT-87`](../testing.md) |

## Preconditions

- The person is an administrator.
- `app.marketing.auto-approve.enabled` is `true` for the automatic approval to run.

## Postconditions

- The pillar has its "Auto-approve" (`auto_approve`) or "Active" (`active`) switch at the chosen value.
- The eligible pending posts of a pillar with auto-approval are `APPROVED` without a reviewer, with reason `AUTO_APPROVED`.

## Main flow

1. The person opens `/admin/social-posts` and, in the "Content pillars" panel, turns on a pillar's "Auto-approve".
2. The client sends `PUT /admin/social-posts/pillars/{code}/auto-approve` with `{"enabled": true}`.
3. The API stores the switch and answers 200 with the pillar (`active`, `autoApprove` and `performance`).
4. Every 15 minutes (`app.marketing.auto-approve.delay-ms`) the system reads every post slotted between now and 24 h ahead (`app.marketing.auto-approve.lead`), the earliest first, with no row limit.
5. A post is eligible when its pillar has auto-approval on, its slot has not arrived yet and is 24 h away or less (`app.marketing.auto-approve.lead`), its Spanish slides are ready and its fact check is `PASSED`.
6. The system approves it with a compare-and-set against the version it read: `APPROVED`, `review.reviewedBy` null, `review.reason = AUTO_APPROVED` and `review.automatic = true`.
7. The page shows "Approved automatically on <date>" in the review; the post goes on to [`UC-MKT-06`](uc-mkt-06-publish-post.md).

## Alternative flows

- 1a. The person turns a pillar's "Active" off: `PUT /admin/social-posts/pillars/{code}/active` with `{"enabled": false}`; the planner stops planning it. For the `WINE_DAY` pillar, no wine days are planned.
- 1b. It is the last active rotating pillar (not counting `APP_FEATURE`): 409 `LAST_ROTATING_PILLAR`; the page shows "It cannot be switched off: it is the last active pillar the planner rotates.".
- 2a. The pillar code does not exist: 404. The body has no `enabled`: 400.
- 1c. Auto-approval is off for the whole app (`autoApproveGloballyEnabled` is `false`): the pillar keeps its switch, nothing is approved and the admin can show that the switch waits for `MARKETING_AUTO_APPROVE_ENABLED`.
- 5a. The fact check is `FLAGGED` or `SKIPPED`, the slides are not ready, the slot is more than 24 h away or has passed: the post stays pending for human review.
- 6a. An administrator edited, rejected or approved the post between the read and the approval: the compare-and-set writes nothing and the post stays as the person left it.

## Business rules

- Auto-approval is off for every pillar (V82) and its job is off by configuration.
- An automatic approval is told apart by a null `reviewedBy` and the `AUTO_APPROVED` reason; there is no reviewer and no email.
- Every pillar starts active (V83); V84 leaves `HUMOR` inactive.

## Diagram

```mermaid
sequenceDiagram
    actor U as Administrator
    participant C as Web or app
    participant API as Vinnot API
    participant DB as PostgreSQL
    participant J as SocialAutoApproveScheduler (15 min)
    U->>C: Turns on "Auto-approve"
    C->>API: PUT /admin/social-posts/pillars/{code}/auto-approve
    API->>DB: content_pillars.auto_approve = true
    API-->>C: 200 ContentPillarResponse
    J->>DB: posts slotted within the next 24 h
    J->>J: pillar with auto-approval, future slot 24 h away or less, slides ready, PASSED
    J->>DB: APPROVED when unchanged (compare-and-set)
```

[View the full “UC-MKT-09 · Auto-approve by pillar” diagram](https://images.vinnot.com/docs/diagrams/v1/en/modules-marketing-use-cases-uc-mkt-09-auto-approve-by-pillar-806e36d9b62b.svg)

## Code

| Layer | Location |
|---|---|
| Backend | [`AutoApproveSocialPostsService.java`](../../../../../backend/src/main/java/com/vinnot/marketing/application/service/AutoApproveSocialPostsService.java), [`ContentPillarAdminService.java`](../../../../../backend/src/main/java/com/vinnot/marketing/application/service/ContentPillarAdminService.java), [`PostReview.java`](../../../../../backend/src/main/java/com/vinnot/marketing/domain/model/PostReview.java), [`ContentPillar.java`](../../../../../backend/src/main/java/com/vinnot/marketing/domain/model/ContentPillar.java), [`SocialPillarAdminController.java`](../../../../../backend/src/main/java/com/vinnot/marketing/infrastructure/web/controller/SocialPillarAdminController.java), [`JdbcContentPillarCatalog.java`](../../../../../backend/src/main/java/com/vinnot/marketing/infrastructure/persistence/JdbcContentPillarCatalog.java), [`SocialAutoApproveScheduler.java`](../../../../../backend/src/main/java/com/vinnot/marketing/infrastructure/scheduling/SocialAutoApproveScheduler.java) |
| Web | `ContentPillarsPanel`, `useContentPillarsPanel`, review label in `SocialPostDetail` |
| App | Pillar switches in `AdminSocialPostsScreen` |

## Automated tests

- Backend: [`AutoApproveSocialPostsServiceTest.java`](../../../../../backend/src/test/java/com/vinnot/marketing/application/service/AutoApproveSocialPostsServiceTest.java), [`ContentPillarAdminServiceTest.java`](../../../../../backend/src/test/java/com/vinnot/marketing/application/service/ContentPillarAdminServiceTest.java), [`ContentPillarTest.java`](../../../../../backend/src/test/java/com/vinnot/marketing/domain/model/ContentPillarTest.java), [`SocialPostPublishingTest.java`](../../../../../backend/src/test/java/com/vinnot/marketing/domain/model/SocialPostPublishingTest.java), [`WeeklyPlannerTest.java`](../../../../../backend/src/test/java/com/vinnot/marketing/domain/service/WeeklyPlannerTest.java), [`SocialPillarAdminControllerTest.java`](../../../../../backend/src/test/java/com/vinnot/marketing/infrastructure/web/controller/SocialPillarAdminControllerTest.java), [`SocialPillarSwitchesPostgresIntegrationTest.java`](../../../../../backend/src/test/java/com/vinnot/marketing/infrastructure/persistence/SocialPillarSwitchesPostgresIntegrationTest.java), [`SocialContentRefinementMigrationPostgresIntegrationTest.java`](../../../../../backend/src/test/java/com/vinnot/marketing/infrastructure/persistence/SocialContentRefinementMigrationPostgresIntegrationTest.java), [`SocialPostPresenterTest.java`](../../../../../backend/src/test/java/com/vinnot/marketing/application/service/SocialPostPresenterTest.java), [`SocialPublishingSchedulersTest.java`](../../../../../backend/src/test/java/com/vinnot/marketing/infrastructure/scheduling/SocialPublishingSchedulersTest.java)
- Web: [`ContentPillarsPanel.test.tsx`](../../../../../frontend-react/src/presentation/components/features/admin/social-posts/ContentPillarsPanel.test.tsx), [`useContentPillarsPanel.test.tsx`](../../../../../frontend-react/src/presentation/components/features/admin/social-posts/useContentPillarsPanel.test.tsx), [`SocialPostDetail.test.tsx`](../../../../../frontend-react/src/presentation/components/features/admin/social-posts/SocialPostDetail.test.tsx), [`adminSocialPosts.service.test.ts`](../../../../../frontend-react/src/application/services/adminSocialPosts.service.test.ts), [`adminSocialPosts.client.test.ts`](../../../../../frontend-react/src/infrastructure/api/clients/adminSocialPosts.client.test.ts)
- App: [`AdminSocialPostsScreen.test.tsx`](../../../../../frontend-mobile/src/presentation/features/admin/AdminSocialPostsScreen.test.tsx), [`SocialPillarList.test.tsx`](../../../../../frontend-mobile/src/presentation/features/admin/social-posts/SocialPillarList.test.tsx), [`useSocialPostSettingsViewModel.test.ts`](../../../../../frontend-mobile/src/presentation/features/admin/social-posts/useSocialPostSettingsViewModel.test.ts), [`adminSocialPosts.service.test.ts`](../../../../../frontend-mobile/src/application/services/adminSocialPosts.service.test.ts), [`adminSocialPosts.client.test.ts`](../../../../../frontend-mobile/src/infrastructure/api/clients/adminSocialPosts.client.test.ts), [`socialPost.test.ts`](../../../../../frontend-mobile/src/domain/admin/socialPost.test.ts)
