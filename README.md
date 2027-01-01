[中文](README.md) | [English](README.en.md)

# StaffDesk · 知华员工绩效管理系统

[知华科技（上海如静知华信息科技有限公司）](https://www.zhuatech.cn/) · v1.0.0 · Spring Boot、Vue 3、MySQL 8.4

面向单店的员工绩效台账。员工在手机登记业绩、查目标和提成，主管复核本组单据，管理员按月核对全店净业绩与提成并锁账。支持部分退款和跨月冲销，不发放工资。

**商业授权或深度定制开发请联系知华科技**　微信 `zhuatech`、`zhuatech2` · [微信二维码](#授权与联系) · [han@zhuatech.cn](mailto:han@zhuatech.cn)

[业务流程](#业务流程) · [安装启动](#安装启动) · [部署与操作手册](docs/operations.md) · [非商业许可](LICENSE)

![门店看板](docs/images/board.png)

## 业务流程

### 员工登记与自查

每个员工只能查看本人数据。明细显示登记时的比例、试算提成、复核结果和退回原因。

<img src="docs/images/mine.png" width="230" alt="个人目标"> <img src="docs/images/sale.png" width="230" alt="手机登记"> <img src="docs/images/phone.png" width="230" alt="本人明细">

### 主管复核

主管可代本组员工登记，登记人与复核人必须不同。待复核和退回单不计入业绩与提成。

<img src="docs/images/receipt.png" width="230" alt="原单详情"> <img src="docs/images/team.png" width="230" alt="团队汇总"> <img src="docs/images/approve.png" width="230" alt="主管复核">

![业绩明细](docs/images/entries.png)

![复核抽屉](docs/images/review.png)

### 目标与提成

按员工设置每月目标和提成比例。修改比例仅影响新单。按每笔业绩金额乘以比例，四舍五入到分再汇总。

![月度目标](docs/images/plan.png)

![提成试算](docs/images/trial.png)

### 锁账与冲销

有待复核单时无法锁账。锁账后原月结算保留不变，退款按原比例在当前月记负数。多次部分退款按累计金额计算应冲提成，扣除已冲部分。

![跨期冲销](docs/images/refund.png)

![结算确认](docs/images/lock.png)

![周期结算](docs/images/months.png)

### 账号与审计

账号按团队和岗位控制范围。支持分页、搜索、停用、密码重置及操作追溯。

![员工账号](docs/images/accounts.png)

[登录页](docs/images/login.png) · [账号详情](docs/images/detail-1440.png) · [编辑账号](docs/images/edit-1440.png)

<img src="docs/images/list-390.png" width="230" alt="查询"> <img src="docs/images/detail-390.png" width="230" alt="员工详情"> <img src="docs/images/edit-390.png" width="230" alt="编辑账号">

![操作日志](docs/images/audit.png)

## 安装启动

准备 Node.js 24.19.0、Docker BuildKit 与支持 --wait 的 Compose v2。首次构建需访问镜像仓库、npm 和 Maven Central。在解压目录运行以下命令。

```sh
node scripts/init-env.js
docker compose config --quiet
docker compose up -d --build --wait --wait-timeout 180
curl -fsS http://127.0.0.1:4350/api/health
```

健康检查返回 UP 后，打开[员工绩效管理系统](http://127.0.0.1:4350/)，使用 admin 和本机 .env 中生成的 ADMIN_PASSWORD 登录。修改密码后创建员工、主管，开账并设置目标与比例。默认仅限本机。手机访问需同源 HTTPS 和 COOKIE_SECURE=true。详见[环境模板](.env.example)及[部署、备份与恢复](docs/operations.md)。

## 工程与验收

[前端](frontend/src)采用 Vue 3、Vite 和本地 Wind 主题。[后端](backend)使用 Java 21、Spring Boot 4.0.7、JDBC、Flyway 和 MySQL 8.4。单店写操作在数据库事务内串行处理。下列命令仅用于独立空库，会写入模拟账号、业绩、冲销和锁账记录。浏览器验收截图保存在 review/v3/screens。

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

公开功能参考[员工看板体验页](https://www.sekahui.com/wap/tiyan_fuwu5_6.php)中的员工业绩查询说明。绩效规则、复核、结算及冲销由本项目独立设计。截图使用模拟数据。首版不含打卡、预约、轮牌、银行付款或薪税计算。

## 授权与联系

[问题反馈](https://github.com/zhuatech-han/zhuatech-staffdesk/issues)请附版本、复现步骤和脱敏截图。贡献代码请附回归测试。安全问题请私下联系 [han@zhuatech.cn](mailto:han@zhuatech.cn)。

使用条件及免责声明见 [LICENSE](LICENSE)，第三方版权与许可见 [Wind 资源说明](vendor/README.md)。设计流程参考 [unslop](https://github.com/heydamir/unslop)，Damir Sokolovsky（@heydamir），[CC BY 4.0](https://creativecommons.org/licenses/by/4.0/)。

本系统由知华科技（上海如静知华信息科技有限公司）提供公开源码学习版本，主要用于个人学习、技术研究与非商业交流。未经书面授权不得商用。企业信息化建设、中小企业数字化转型、中小企业 AI 转型、私有化部署、软件外包、软件项目外包、软件实施、FDE 外包、OPC 技术支持及深度定制开发，请访问知华科技官网 <https://www.zhuatech.cn/>，或添加微信 zhuatech、zhuatech2 咨询。

**商业授权或深度定制开发请联系知华科技**

| 微信 zhuatech | 微信 zhuatech2 |
| --- | --- |
| <img src="public/brand/wechat-zhuatech.png" width="180" alt="微信 zhuatech"> | <img src="public/brand/wechat-zhuatech2.png" width="180" alt="微信 zhuatech2"> |
