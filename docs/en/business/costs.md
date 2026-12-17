# Current costs

How much it costs to run Vinnot today, per month and per year. The figures were read on
2026-10-29 from each provider's console (AWS, GitHub, Cloudflare, OpenAI, Google Cloud,
Expo and Apple); AWS was updated with the closed November 2026 bill, without the RDS
instance that was deleted on 2026-12-03. They are an **estimate** of recurring spend:
some items are variable. For how this changes at larger scale, see
[Capacity and cost projections](capacity-and-cost-projections.md).

## At a glance

- **Per month:** about **USD 83 to 95** (82.77 with October's AI spend; 95.37 if AI
  reaches its cap).
- **Per year:** about **USD 993 to 1,144**, plus a one-time USD 25 for Google Play.
- **The two largest items:** AWS (about USD 38 per month) and GitHub Actions minutes
  (about USD 33 per month).
- **Free by plan or allowance:** CloudFront, Cloudflare (DNS, Workers, R2, Access),
  Google Maps, Expo and push notifications.

## Monthly cost

Read on 2026-10-29; AWS comes from the November 2026 bill. Apple and the domain are paid
yearly; here they are prorated per month.

| Item | Provider | USD per month | Type | Detail |
|---|---|---:|---|---|
| Infrastructure | AWS | 38.20 | Fixed and variable | November 2026 bill (USD 42.35) minus RDS (4.15), deleted on 2026-12-03 ([breakdown](#aws-breakdown)) |
| Continuous integration | GitHub Actions | 33.05 | Variable | USD 45.45 gross minus USD 12.40 included in the Free plan |
| Artificial intelligence | OpenAI | 2.40 | Variable, capped | October spend; prepaid credit without auto-reload, with a USD 15 project limit; the app stops at USD 15 (`AI_MONTHLY_LIMIT_USD`) |
| Developer account | Apple | 8.25 | Fixed | USD 99 per year ÷ 12 |
| `vinnot.com` domain | Cloudflare Registrar | 0.87 | Fixed | USD 10.46 per year ÷ 12 |
| DNS, Workers, R2 and Access | Cloudflare | 0.00 | — | Free plans; R2 within the free allowance |
| Maps | Google Maps Platform | 0.00 | — | USD 0 over the last 30 days |
| App builds and updates | Expo EAS | 0.00 | — | Free plan |
| Ticket payments | Mercado Pago | 0.00 | — | No fixed cost; the fee is deducted from the seller on each sale |
| **Total** | | **82.77** | | |

Arithmetic: 38.20 + 33.05 + 2.40 + 8.25 + 0.87 = **82.77**. If AI uses its whole USD 15
cap: 82.77 − 2.40 + 15.00 = **95.37**.

### Monthly cost split

```mermaid
pie showData
    title Estimated monthly cost by provider in USD
    "AWS" : 38.20
    "GitHub Actions" : 33.05
    "Apple, prorated" : 8.25
    "OpenAI" : 2.40
    "Domain, prorated" : 0.87
```

[View the full “Monthly cost split” diagram](https://images.vinnot.com/docs/diagrams/v1/en/business-costs-4c638ed7df1a.svg)

## AWS breakdown

November 2026 bill, closed, region us-east-1. The architecture
behind these costs is in
[AWS deployment](../infra/architecture/aws-deployment.md#persistence-and-cost) and in
[Low-cost development](../infra/operations/low-cost-dev.md).

| Service | USD | Detail |
|---|---:|---|
| EC2 | 23.36 | Two t3a.small hosts at USD 0.0188 per hour: production around the clock; development stops at night |
| Public IPv4 (VPC) | 7.21 | USD 0.005 per hour per address |
| RDS | 4.15 | Development `db.t4g.micro` instance, stopped and unused. It was deleted with all its snapshots on 2026-12-03, so it no longer bills from December ([savings opportunity](#savings-opportunities)) |
| EBS disks | 3.84 | gp3 at USD 0.08 per GB-month |
| S3, ECR, Secrets Manager and CloudWatch | 3.79 | Approximate value from the bill |
| CloudFront, Lambda, SNS, SQS and data transfer | 0.00 | CloudFront on the flat-rate Free plan; the rest within free allowances |
| **November total** | **42.35** | Without RDS: about **38.20** per month from December (42.35 − 4.15) |

**Spend alert:** an AWS Budget of USD 45 per month notifies when the bill exceeds that
amount. It is an alert, not a hard stop: AWS stops no resource when the limit is reached.

The account still has USD 1.01 of a promotional AWS credit, expiring 2027-06-11. No
AWS free-tier allowance is left.

### AWS bill over time

| Month | USD | What changed |
|---|---:|---|
| April to July 2026 | 0.00 | No spend |
| August 2026 | 10.57 | First month with spend |
| September 2026 | 22.03 | Includes ECS (2.17) and an ELB load balancer (1.69), which went away with the move to one host per environment |
| October 2026 | 38.74 (projection) | First full month with two hosts: the production host was launched on 2026-09-29 |
| November 2026 | 42.35 | Two t3a.small hosts 23.36, public IPv4 7.21, RDS 4.15, EBS 3.84 and S3, ECR, Secrets Manager and CloudWatch about 3.79 |
| From December 2026 | about 38.20 (estimate) | Without RDS, deleted on 2026-12-03 |

```mermaid
xychart-beta
    title "Monthly AWS bill in USD"
    x-axis ["August 2026", "September 2026", "October 2026", "November 2026"]
    y-axis "USD" 0 --> 45
    bar [10.57, 22.03, 38.74, 42.35]
```

[View the full “AWS bill over time” diagram](https://images.vinnot.com/docs/diagrams/v1/en/business-costs-f93e054f952d.svg)

The rise from August to October does not come from usage: it comes from turning on the
production infrastructure (a second host, its disk and its public IPv4) and from using
up the credits.

## Annual cost

| Item | USD per year | Arithmetic |
|---|---:|---|
| AWS | 458.40 | 38.20 × 12, without RDS |
| GitHub Actions | 396.60 | 33.05 × 12 |
| OpenAI | 28.80 to 180.00 | 2.40 × 12 at October's spend; 15.00 × 12 at the cap |
| Apple Developer Program | 99.00 | Renews on 2027-07-22 |
| `vinnot.com` domain | 10.46 | Renews on 2027-04-23; Cloudflare notes that .com rises to USD 11.17 from 2026-11-01 |
| **Total** | **993.26 to 1,144.46** | |

Arithmetic: 458.40 + 396.60 + 28.80 + 99.00 + 10.46 = **993.26**; with AI at its cap,
458.40 + 396.60 + 180.00 + 99.00 + 10.46 = **1,144.46**. With the domain at USD 11.17 from
the next renewal, the total rises by USD 0.71.

## One-time payments

| Item | USD | When |
|---|---:|---|
| Google Play Console registration | 25.00 | Once, when the developer account is created |

## App stores

| Store | Cost | Status |
|---|---|---|
| Apple Developer Program | USD 99 per year, individual account | Active; renews on 2027-07-22 |
| Google Play Console | USD 25, one time | Active |
| Apple Paid Applications Agreement | No cost; an agreement separate from the membership | Required before selling in-app subscriptions ([Monetization and plans](monetization.md#store-economics)) |

The stores charge nothing on event tickets: they are sold through Mercado Pago, outside
the store.

## Fixed and variable costs

| Type | Items | What drives them |
|---|---|---|
| Fixed | Production host, EBS disks, public IPv4, Secrets Manager, ECR, Apple and domain | The number of hosts and environments, not the number of users |
| Semi-fixed | Development host | Hours switched on; it stops from 02:00 to 09:00 Argentina time ([Low-cost development](../infra/operations/low-cost-dev.md)) |
| Variable with development | GitHub Actions | Number of PRs, pushes and deployments |
| Variable with usage | OpenAI, Gemini, SES, S3 requests | Actual use of the platform; OpenAI and the Gemini catalog research (#568, not yet in the October reading) share one cap in the app ([Resource protection](../backend/architecture/resource-protection.md)) |
| Variable with sales | Mercado Pago fee | Paid by each ticket's seller, not by Vinnot |
| Free up to a limit | CloudFront, R2, Workers, Google Maps, Expo | Monthly allowances; above them a plan change is needed ([Capacity and cost projections](capacity-and-cost-projections.md)) |

## What is free and why

| Service | Why it costs nothing | Limit that matters |
|---|---|---|
| CloudFront (production and development web) | Flat-rate Free plan, declared in [`production-web-stack.json`](../../../infra/aws-low-cost/production-web-stack.json) | 1 million requests and 100 GB per month, no overage charges |
| Cloudflare R2 | Usage fits the free allowance: 0.61 GB-months, 165,000 class B and 39,000 class A operations in October | 10 GB, 1 million class A and 10 million class B per month |
| Cloudflare Workers, DNS and Access | Free plans | 100,000 Workers requests per day |
| Google Maps | The Maps SDK for Android and iOS is free; the web uses the JavaScript API within the free allowance | 10,000 map loads per month on the web |
| Expo EAS | Free plan; Android builds are compiled locally | 1,000 update users per month; 15 iOS and 15 Android builds per month |
| Expo push notifications | Free | 600 notifications per second per project |
| SES | Pay as you go, at low volume | USD 0.10 per 1,000 emails |

## Savings opportunities

Findings from the review, ordered by savings. Only the first one is applied.

| Finding | Estimated savings | Tradeoff |
|---|---:|---|
| Delete the stopped development RDS instance and its backups | USD 4.15 per month per the November bill (USD 49.80 per year) | **Applied on 2026-12-03:** the `vinnot-dev-postgres` instance and all its snapshots were deleted. The code does not use RDS; the database runs in a container on each host ([`compose.postgres.yml`](../../../infra/aws-low-cost/compose.postgres.yml)) |
| Reduce GitHub Actions minutes | Part of USD 33 per month | See the next table |
| Switch the development host off for more hours (for example, only 09:00 to 21:00 on weekdays) | About USD 4.76 per month | Development unavailable at night and on weekends |
| Remove the development host's public IPv4 | USD 3.65 per month | The address is billed whether the host runs or not. It needs another inbound path, such as a Cloudflare tunnel, and changes to deployment and the TLS certificate |
| Move the hosts to Graviton (t4g.small instead of t3a.small) | USD 1.46 per host per month | The backend image is built for `linux/amd64` only ([`deploy-backend-dev.yml`](../../../.github/workflows/deploy-backend-dev.yml), [`production-release.yml`](../../../.github/workflows/production-release.yml)); an arm64 image is needed |

### Options for GitHub Actions

GitHub Actions is the largest variable item. CI already runs only the tests of the
affected components ([`ci-impact.mjs`](../../../scripts/ci-impact.mjs)), already caches
Maven and npm dependencies ([`ci.yml`](../../../.github/workflows/ci.yml)), and native iOS
validation runs only with a label on the PR.

| Option | Effect | Tradeoff |
|---|---|---|
| Group a batch of changes into one PR | Fewer full CI runs; already the team's practice | Larger reviews |
| Docker layer cache in the image build | Shorter image builds; today `deploy-backend-dev.yml` uses no `cache-from` | The cache takes part of the 10 GB Actions cache |
| Self-hosted runner | Own minutes are not billed | The machine must be maintained and isolated: it runs repository code with access to deployment secrets |
| Make the repository public | Standard runners are free for public repositories | Exposes all the code and its history. A business decision, not a technical one |
| Keep macOS to a minimum | A macOS minute costs USD 0.062 and a Linux minute USD 0.006 | Already applied: iOS is validated on demand only |

## Sources

AWS Billing and Cost Explorer, GitHub Billing, Cloudflare, OpenAI, Google Cloud Billing,
Expo and Apple Developer consoles, read on 2026-10-29, and the November 2026 AWS bill.
Public prices:

- AWS pricing for EC2, EBS, VPC, RDS, S3, SES, ECR, CloudWatch and Secrets Manager: https://aws.amazon.com/ec2/pricing/on-demand/
- CloudFront flat-rate plans: https://aws.amazon.com/cloudfront/pricing/
- Cloudflare R2: https://developers.cloudflare.com/r2/pricing/
- Cloudflare Workers: https://developers.cloudflare.com/workers/platform/pricing/
- .com price increase: https://tldes.com/pages/com-price-increase-2026
- Apple Developer Program: https://developer.apple.com/programs/enroll/
- Google Play Console registration: https://support.google.com/googleplay/android-developer/answer/6112435
- Expo: https://expo.dev/pricing
- Google Maps Platform: https://developers.google.com/maps/billing-and-pricing/pricing
- GitHub Actions: https://docs.github.com/en/billing/reference/actions-runner-pricing
