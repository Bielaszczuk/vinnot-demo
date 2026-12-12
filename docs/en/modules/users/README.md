# Users and account

Everything a person does with their account: sign up, verify the email, sign in
with a password or with Google or Apple, keep the session, edit their profile,
change password, email or language, and deactivate or delete the account. In the
app it also covers the welcome screen, home and tab navigation.

- Module code: `USR`.
- Backend: package [`user`](../../../../backend/src/main/java/com/vinnot/user/).
- [Use cases](use-cases/README.md) · [Requirements](requirements.md) ·
  [Architecture](architecture.md) · [Testing](testing.md)

## Actors

| Actor | What they do in this module |
|---|---|
| Visitor | Signs up, verifies the email, signs in and recovers the password |
| Signed-in user | Keeps the session, edits the profile and manages the account |
| Identity provider | Google or Apple hand over a credential that the API validates |
| Email service | Delivers verification, recovery and email change links, and security notices |

Roles (`USER`, `MODERATOR`, `PARTNER`, `ADMIN`) are in
[`Role.java`](../../../../backend/src/main/java/com/vinnot/user/domain/valueobject/Role.java). Every new account starts as
`USER`; an administrator assigns the other roles.

## Business rules

| Rule | Detail | Where |
|---|---|---|
| Username | Trimmed and lowercased; 3 to 40 characters; letters, digits, dot, hyphen and underscore; starts and ends with a letter or digit; unique | [`Username.java`](../../../../backend/src/main/java/com/vinnot/user/domain/valueobject/Username.java) |
| Password | At least 8 characters with an uppercase letter, a lowercase letter and a digit | [`Password.java`](../../../../backend/src/main/java/com/vinnot/user/domain/valueobject/Password.java) |
| Email | Unique; verified with a single-use link | [`User.java`](../../../../backend/src/main/java/com/vinnot/user/domain/model/User.java) |
| Phone | Optional and private; E.164 format (`+` and country code) | [`User.java`](../../../../backend/src/main/java/com/vinnot/user/domain/model/User.java) |
| Language and time zone | `es` or `en` and an IANA identifier; default `es` and `America/Argentina/Buenos_Aires` | [`PreferredLanguage.java`](../../../../backend/src/main/java/com/vinnot/user/domain/valueobject/PreferredLanguage.java) |
| Session | 15-minute access token and 7-day refresh token, rotated on every use | `backend/src/main/resources/application.yml` |
| Revocation | Changing password, email or roles, deactivating or locking increments `sessionVersion` and voids tokens issued before | [`User.java`](../../../../backend/src/main/java/com/vinnot/user/domain/model/User.java) |
| Email links | Verification: 1440 minutes; reset and email change: 60 minutes; single use | [`AccountActionTokenConfiguration.java`](../../../../backend/src/main/java/com/vinnot/user/infrastructure/config/AccountActionTokenConfiguration.java) |
| Last administrator | The last active administrator cannot be deactivated or deleted | [`AdminUserSafety.java`](../../../../backend/src/main/java/com/vinnot/user/application/service/AdminUserSafety.java) |
| Social sign-up | Creates the account with a generated username (`vinnoter-…`) and pending onboarding | [`User.java`](../../../../backend/src/main/java/com/vinnot/user/domain/model/User.java) |
| Own password | `hasPassword` says whether the account has a password its owner chose (registration, change or reset). Accounts created with Google or Apple have none until they use the reset link; a local account that later links a provider keeps its own | [`User.java`](../../../../backend/src/main/java/com/vinnot/user/domain/model/User.java) |
| Points and seal | Completing the profile (photo, first and last name and phone number) earns 5 points once; the profile header shows the seal, the points and the progress (`GET /users/me/points`); a locked or inactive account hides the seal and permanent deletion removes the points | [Points and seals](../gamification/README.md) |

## Account states

```mermaid
stateDiagram-v2
    [*] --> Unverified: email sign-up
    [*] --> OnboardingPending: social sign-up
    Unverified --> Active: verifies the email
    OnboardingPending --> Active: chooses a username
    Active --> Deactivated: the person deactivates it
    Deactivated --> Active: reactivates on sign-in
    Active --> Locked: an administrator locks it
    Active --> Locked: exhausts the daily catalog quota
    Locked --> Active: an administrator unlocks it
    Active --> [*]: permanent deletion
    Deactivated --> [*]: permanent deletion
```

[View the full “Account states” diagram](https://images.vinnot.com/docs/diagrams/v1/en/modules-users-readme-ecb3344c7d6b.svg)

`active`, `locked`, `email_verified` and `onboarding_completed` are independent
columns of `users`; the diagram shows the paths the code allows. Locking and
unlocking belong to the administration module. An account that exhausts the daily
catalog quota is also locked automatically, with the same suspension an
administrator applies (reason `TERMS_VIOLATION`, security event
`ACCOUNT_AUTO_SUSPENDED`); administrators and moderators are exempt and only an
administrator unlocks it
([daily quota](../../backend/architecture/security-and-authorization.md#daily-catalog-quota)).

## Where it lives

| Part | Location |
|---|---|
| API | Controllers [`AuthController`](../../../../backend/src/main/java/com/vinnot/user/infrastructure/web/controller/AuthController.java), [`BrowserAuthController`](../../../../backend/src/main/java/com/vinnot/user/infrastructure/web/controller/BrowserAuthController.java) (web, with a cookie), [`UserController`](../../../../backend/src/main/java/com/vinnot/user/infrastructure/web/controller/UserController.java) and [`ReauthenticationController`](../../../../backend/src/main/java/com/vinnot/user/infrastructure/web/controller/ReauthenticationController.java) |
| Web | Pages in [`pages/public`](../../../../frontend-react/src/presentation/pages/public/) and [`pages/user`](../../../../frontend-react/src/presentation/pages/user/); session in [`AuthProvider`](../../../../frontend-react/src/app/providers/AuthProvider.tsx) |
| App | Screens in `frontend-mobile/app/(auth)`, `frontend-mobile/app/(onboarding)` and `frontend-mobile/app/(app)/(tabs)`; session in [`AuthProvider`](../../../../frontend-mobile/src/presentation/providers/AuthProvider.tsx) |

The profile also shows data from other modules: notification preferences and
push devices ([Notifications](../notifications/README.md)) and the nearby events
area ([Events and tickets](../events/README.md)). Terms acceptance does not appear
in the profile: it is asked for before entering the application
([Legal](../legal/README.md)).

## Data

Module tables, created in `V1__baseline_schema.sql` and `V5` and extended in
`V6`, `V7`, `V15`, `V17`, `V28`, `V39`, `V57`, `V62`, `V72` (sign-in lockout), `V73`
(security events) and `V87` (bio and cellar visibility). Recovery requests have no table
of their own: they use the shared external-effects outbox.

```mermaid
erDiagram
    users ||--o{ user_roles : has
    roles ||--o{ user_roles : grants
    roles ||--o{ role_permissions : includes
    permissions ||--o{ role_permissions : in
    users ||--o{ refresh_tokens : owns
    users ||--o{ social_identities : links
    users |o--o{ security_events : records
    users ||--o{ user_action_tokens : receives
    users {
        uuid id PK
        varchar email UK
        varchar username UK
        varchar password
        boolean password_set
        varchar first_name
        varchar last_name
        varchar phone_number
        varchar profile_image_url
        boolean active
        boolean locked
        varchar lock_reason
        boolean email_verified
        boolean onboarding_completed
        varchar preferred_language
        varchar timezone
        bigint session_version
        bigint revision
        timestamptz last_login_at
        integer failed_login_attempts
        timestamptz login_locked_until
        varchar bio
        varchar cellar_visibility
    }
    roles {
        uuid id PK
        varchar name
    }
    permissions {
        uuid id PK
        varchar code
    }
    user_roles {
        uuid user_id FK
        uuid role_id FK
    }
    role_permissions {
        uuid role_id FK
        uuid permission_id FK
    }
    refresh_tokens {
        bigint id PK
        uuid user_id FK
        varchar token_hash
        timestamptz expires_at
        timestamptz revoked_at
        varchar replaced_by_token_hash
        bigint session_version
    }
    social_identities {
        uuid id PK
        uuid user_id FK
        varchar provider
        varchar provider_subject
        varchar provider_email
    }
    user_action_tokens {
        uuid id PK
        uuid user_id FK
        varchar token_type
        varchar token_hash UK
        varchar target_value
        timestamptz expires_at
        timestamptz used_at
    }
    security_events {
        bigint id PK
        uuid user_id FK
        varchar event_type
        varchar ip_address
        varchar user_agent
        timestamptz created_at
    }
```

[View the full “Users and account · Data” diagram](https://images.vinnot.com/docs/diagrams/v1/en/modules-users-readme-821af4c3b225.svg)

Most foreign keys to `users` use `ON DELETE CASCADE`, so the account's own data
goes with it. Records that must outlive the account use `ON DELETE SET NULL` and
only lose the link to the person: `security_events.user_id` (V73), moderation
reports and decisions (`community_reports`, `community_report_actions`, V24, and
`review_publication_decisions`, V26), payment checkout attempts (buyer and
organizer, V77), the reviewer of a wine submission (V11), the author of a catalog
wine (`wines.created_by`, V1) and the staff columns of announcements, push
switches, minimum app versions and social posts (V59, V60, V69, V78). The full model is in the
[backend DER](../../backend/data/database-model.md).
