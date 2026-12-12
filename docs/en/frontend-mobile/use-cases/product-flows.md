# Mobile functional map

## Purpose and scope

This map links to detailed workflows. Each document distinguishes actor, input,
presentation state, application operation and backend authority. A service
method does not imply that every screen exposes it.

## Workflows

- [Public information, policies and support](../../modules/support/architecture.md)

| Area | Document | Content |
|---|---|---|
| Identity | [Authentication and account](../../modules/users/architecture.md) | Login, social, bootstrap, refresh, action links, profile |
| Discovery | [Catalog and detail](../../modules/wines/architecture.md) | Text, filters, pagination, navigation, related queries |
| AI | [Profiles and comparisons](../../modules/ai/architecture.md) | Read/generate, language, selection, cache |
| User | [Cellar](../../modules/cellar/architecture.md#app) and [reviews](../../modules/reviews/architecture.md#app) | Personal entries, reviews, likes, comments |
| Geography | [Events](../../modules/events/architecture.md#app), [wineries](../../modules/wineries/architecture.md#app) and [routes](../../modules/wine-routes/architecture.md#app) | Discovery, registration, Mercado Pago payment, maps, stops |
| Management | [Administration and moderation](../../modules/admin/architecture.md#app) | Roles, catalog and moderation |

## Scanning: platform boundary

Label recognition is exclusive to mobile.
The [scanning use case](../../modules/wines/architecture.md) covers capture, OCR, results,
manual search, forms retaining the image and own submissions.
In "My submitted wines" a moderator's decision reason is read from
`decisionReasonCode` and shown with the same translated labels the moderator
picked from (for example "The label photo is hard to read"); "Other" and older
decisions without a code show the moderator's own text (`reviewReason`), and an
automatic review keeps its translated `reasonCode`. Traceability:
[submissionReason.ts](../../../../frontend-mobile/src/presentation/features/wine/submissionReason.ts),
[wines.service.ts](../../../../frontend-mobile/src/application/services/wines.service.ts).

## Cross-cutting reading

- [Remote state and transport](../architecture/remote-state-and-transport.md)
- [Platform, language and persistence](../architecture/platform-and-localization.md)
- [Product sequences and states](../diagrams/product-processes.md)
- [Testing strategy](../testing/strategy.md)

Loading, empty, failure, success and cancellation are documented per operation.
Testing matrices define verification criteria without asserting nonexistent
coverage. Defects and change proposals remain outside the canonical corpus.

## Community and moderation

Reviews and comments provide contextual reports, author reports and confirmed blocking. Events/routes provide reporting. Profile links to personal cases and unblocking; administration supports review and removal of reviews/comments with a required reason. See the [community contract](../../modules/community/architecture.md).

The report sheet has no Back button; while reporting, its Cancel and Send actions stay in a sticky footer, and choosing "Other" shows a hint that a short description is required. A repeated report of the same content returns the same receipt. Blocked users are unblocked with a button whose spoken label names the user.

## Public profile and points

- A public profile that answers 404 shows the not-found state and drops any cached copy; other errors keep the last loaded profile. A suspended account's profile stays visible.
- The profile carries no roles. Quiz taste traits are owner-only, so another viewer may receive `tasteTraits: null`.
- Profile counters, community metrics and the points progress bar read a combined label and value to screen readers; a hidden cellar count is read as hidden. The language picker reports the selected language as checked.
- Aroma family percentages are rounded with the largest-remainder method, so the shown whole percents add up to the rounded total.
- The bio limit (160) counts characters as code points, so an emoji counts as one character in both the counter and the validator.
- Follow suggestions show how many reviews each person has written.
- The taste quiz prompt waits until points have loaded and any points celebration or welcome has closed.
