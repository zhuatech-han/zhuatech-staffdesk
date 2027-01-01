[中文](README.md) | [English](README.en.md)

# StaffDesk · Employee performance and commissions

[ZhiHua Technology (Shanghai Rujing Zhihua Information Technology Co., Ltd.)](https://www.zhuatech.cn/) · v1.0.0 · Spring Boot, Vue 3 and MySQL 8.4

A single-store ledger for monthly targets, sales and commissions. Employees submit work from their phones. Supervisors review entries for their team. An administrator closes each month and tracks adjustments against the original sale. StaffDesk does not process payroll or transfer money.

For licensing and customization contact [han@zhuatech.cn](mailto:han@zhuatech.cn) or [jack@zhuatech.cn](mailto:jack@zhuatech.cn). WhatsApp [+86 17521234993](https://wa.me/8617521234993).

[Screenshots](#screenshots) · [Installation](#installation) · [Operator guide in Chinese](docs/operations.md) · [Non-commercial license](LICENSE)

![Store dashboard](docs/images/board.png)

## Screenshots

### Employee self-service

Employees see only their own records. Each entry keeps its original commission rate, calculated amount and review outcome.

<img src="docs/images/mine.png" width="230" alt="Monthly progress"> <img src="docs/images/sale.png" width="230" alt="Submit a sale"> <img src="docs/images/phone.png" width="230" alt="My entries">

### Team review

Supervisors can submit entries for their own team. A different person must approve them. Pending and rejected amounts are excluded from totals.

<img src="docs/images/receipt.png" width="230" alt="Entry details"> <img src="docs/images/team.png" width="230" alt="Team dashboard"> <img src="docs/images/approve.png" width="230" alt="Approval">

![Entries](docs/images/entries.png)

![Review drawer](docs/images/review.png)

### Targets and commission rules

Set one monthly target and rate per employee. Rate changes apply to new entries. The server rounds each commission half up to the nearest CNY cent before summing.

![Monthly plan](docs/images/plan.png)

![Commission preview](docs/images/trial.png)

### Refunds and monthly close

Resolve all pending entries before closing a month. A subsequent refund posts to the active month at the original rate. StaffDesk rounds commission on cumulative refunds and subtracts amounts already reversed. Closed totals stay unchanged.

![Cross-period reversal](docs/images/refund.png)

![Confirm closing](docs/images/lock.png)

![Settlement history](docs/images/months.png)

### Accounts and audit

Search accounts by team or name. Disable access, reset passwords and inspect activity.

![Accounts](docs/images/accounts.png)

[Login](docs/images/login.png) · [Account details](docs/images/detail-1440.png) · [Account editor](docs/images/edit-1440.png)

<img src="docs/images/list-390.png" width="230" alt="Search"> <img src="docs/images/detail-390.png" width="230" alt="Details"> <img src="docs/images/edit-390.png" width="230" alt="Edit">

![Audit history](docs/images/audit.png)

## Installation

Use Node.js 24.19.0, Docker with BuildKit and Compose v2 with --wait. The first build needs registry, npm and Maven Central access. Run in the extracted source directory.

```sh
node scripts/init-env.js
docker compose config --quiet
docker compose up -d --build --wait --wait-timeout 180
curl -fsS http://127.0.0.1:4350/api/health
```

When health returns UP, open [StaffDesk](http://127.0.0.1:4350/). Sign in as admin with the generated ADMIN_PASSWORD from your private .env file. Change the password, add staff and a supervisor with matching team names, open a month, then set targets and rates. The Chinese interface displays Shanghai time. Access defaults to localhost. Use same-origin HTTPS and COOKIE_SECURE=true for other devices. See the [environment template](.env.example) and [backup and recovery guide](docs/operations.md).

## Engineering and verification

[Vue 3, Vite and local Wind assets](frontend/src) connect to a [Java 21 and Spring Boot 4.0.7 service](backend) with JDBC, Flyway and MySQL 8.4. A store-level database lock serializes writes. Run these tests against isolated, empty databases only. They create synthetic employees, sales, reversals and a closed period.

```sh
npm ci --ignore-scripts
npm run verify
npx playwright install chromium
WEB_PORT=18580 node scripts/init-env.js .env.qa
WEB_PORT=18680 node scripts/init-env.js .env.restore
docker compose --env-file .env.qa -p staffdesk20qa up -d --build --wait --wait-timeout 180
CHANNEL=chromium npm test
sh test/recovery.sh
docker compose --env-file .env.qa -p staffdesk20qa stop
docker compose --env-file .env.restore -p staffdesk20restore stop
```

The [public employee dashboard](https://www.sekahui.com/wap/tiyan_fuwu5_6.php) describes employee performance lookup. Commission rules, approval, adjustments and period closing are independent designs. Screenshots show synthetic records. Attendance, bookings, staff rotation, tax calculation and payments are out of scope.

## Support and terms

Include versions, steps and sanitized screenshots in [issues](https://github.com/zhuatech-han/zhuatech-staffdesk/issues). Include regression tests with contributions. Report security concerns privately to [han@zhuatech.cn](mailto:han@zhuatech.cn).

The source is available for personal study, technical research and non-commercial exchange. Commercial use, enterprise deployment and custom development require prior written authorization. Provided as is without warranty under the [ZhuaTech Non-Commercial Source License](LICENSE). [Third-party terms](vendor/README.md) remain in effect. Design process adapted from [unslop](https://github.com/heydamir/unslop) by Damir Sokolovsky (@heydamir), [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/).

| WeChat zhuatech | WeChat zhuatech2 |
| --- | --- |
| <img src="public/brand/wechat-zhuatech.png" width="180" alt="WeChat zhuatech"> | <img src="public/brand/wechat-zhuatech2.png" width="180" alt="WeChat zhuatech2"> |
