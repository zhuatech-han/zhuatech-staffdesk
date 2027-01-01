// 知华科技 · https://www.zhuatech.cn/ · 微信 zhuatech / zhuatech2
import { client, pass, base, count } from "./helpers.js";
import assert from "node:assert/strict";
import { setTimeout as delay } from "node:timers/promises";
const admin = await client("admin");
assert.equal((await admin.page("accounts")).total, 1, "验收仅使用独立空库");
assert.equal((await fetch(base + "/api/me")).status, 401);
assert.equal(
  (await fetch(base + "/api/change", { method: "POST" })).status,
  403,
);
let ym = "2026-12";
const names = [
  "林珊",
  "周启明",
  "余晓青",
  "邵文",
  "魏南",
  "方知远",
  "韩星",
  "白梦",
  "江月",
  "苏宁",
  "唐乐",
  "沈玉",
];
for (const [i, title] of names.entries()) {
  const login = "emp" + String(i + 1).padStart(2, "0");
  await admin.change("create", {
    login,
    title,
    role: "staff",
    team: i < 6 ? "滨江组" : "湖西组",
    password: pass(login),
  });
}
await admin.change("create", {
  login: "lead",
  title: "何清",
  role: "manager",
  team: "滨江组",
  password: pass("lead"),
});
await admin.change("open", { ym });
const staff = await client("emp01"),
  lead = await client("lead"),
  other = await client("emp07");
const rev = async () => (await admin.page("board")).revision;
const plan = async (login, rate, target) =>
  admin.change("plan", { login, rate, target, ym, revision: await rev() });
const sale = (who, login, code, amount, status, memo = "年度维护服务") =>
  who.change("sale", { ym, login, code, amount, memo }, status);
const approve = (who, code, status) =>
  who.change("approve", { ym, code }, status);
const close = async (status) =>
  admin.change("close", { ym, revision: await rev() }, status);
assert.equal((await staff.page("board")).total, 1);
assert.equal((await lead.page("board")).total, 6);
assert.equal((await lead.page("entries")).people.length, 6);
assert.equal((await admin.page("board", "&page=2")).rows.length, 2);
for (const k of ["accounts", "audit", "months"]) await lead.page(k, "", 403);
await staff.page("accounts", "", 403);
await lead.change("plan", { ym }, 403);
await staff.change("close", { ym }, 403);
await sale(staff, "emp02", "FAKE", "100", 403);
await sale(lead, "emp07", "FAKE", "100", 403);
await sale(staff, "emp01", "BAD", "5.555", 400);
await sale(staff, "emp01", "BAD", "0", 400);
await plan("emp01", "10", "10000");
assert.equal((await staff.call("trial?amount=0.05&rate=10")).fee, "0.01");
await staff.call("trial?amount=0.05&rate=101", null, 400);
const stale = await rev();
await sale(admin, "emp01", "FAKE", "100", 403);
await sale(staff, "emp01", "XS-1212", "100.05");
await sale(staff, "emp01", "XS-1212", "100.05", 409);
await close(409);
await approve(staff, "XS-1212", 403);
const race = async (jobs) =>
  assert.deepEqual(
    (await Promise.all(jobs)).map((x) => x.status).sort(),
    [200, 409],
  );
await race([
  approve(lead, "XS-1212", [200, 409]),
  approve(admin, "XS-1212", [200, 409]),
]);
await sale(other, "emp07", "XS-1213", "98.00");
await approve(lead, "XS-1213", 403);
await approve(admin, "XS-1213");
assert.equal((await lead.page("entries", "&keyword=XS-1213")).total, 0);
assert.equal((await other.page("entries", "&keyword=XS-1212")).total, 0);
assert.equal((await staff.page("board")).metrics.fee, "10.01");
await admin.change("close", { ym, revision: stale }, 409);
const locked = { ym, revision: await rev() };
await race([1, 2].map(() => admin.change("close", locked, [200, 409])));
await close(409);
await sale(staff, "emp01", "LATE", "2", 409);
await admin.change("plan", { ym }, 409);
console.log("本人、团队、越权、舍入、重复单、并发复核和并发锁账通过");
ym = "2027-01";
await admin.change("open", { ym: "2027-02" }, 409);
await admin.change("open", { ym });
await plan("emp01", "12.50", "12000");
const refund = (who, code, amount, status) =>
  who.change(
    "refund",
    { ym, origin: "XS-1212", amount, code, memo: "跨月退订" },
    status,
  );
await refund(other, "CW-01", "100", 403);
await lead.change(
  "refund",
  { ym, origin: "XS-1213", amount: "1", code: "ERR", memo: "越权" },
  403,
);
await refund(lead, "CW-01", "0.05");
await refund(lead, "CW-01", "0.05", 409);
await race(
  ["CW-02", "CW-03"].map((code) => refund(admin, code, "100", [200, 409])),
);
await refund(admin, "CW-04", "0.01", 409);
assert.equal((await staff.page("board")).metrics.fee, "-10.01");
assert.equal(
  (await staff.page("board", "&month=2026-12")).metrics.net,
  "100.05",
);
assert.equal((await admin.page("months")).rows[1].net, "198.05");
assert.equal(
  (await admin.page("audit", "&keyword=" + encodeURIComponent("结算锁账")))
    .total,
  1,
);
console.log("跨期部分冲销、原费率、超额和重复拦截、历史结算不变通过");
const amounts = ["13420.50", "10800", "8650", "7400", "6688", "5700"];
const memos = [
  "年度保养续签",
  "冬季养护服务",
  "上门检修",
  "配件销售",
  "设备清洁",
  "延保服务",
];
for (let i = 0; i < 6; i++) {
  const login = "emp0" + (i + 1);
  await plan(login, i % 2 ? "8.50" : "12.50", i < 2 ? "12000" : "9000");
  await sale(lead, login, "YW-010" + i, amounts[i], 200, memos[i]);
  await approve(lead, "YW-010" + i, 403);
  await approve(admin, "YW-010" + i);
  await delay(250);
}
await sale(staff, "emp01", "FW-0183", "980", 200, "保养续签");
await lead.change("reject", { ym, code: "FW-0183", reason: "原合同号需核实" });
await sale(staff, "emp01", "FW-0184", "1360", 200, "季度维护");
await sale(lead, "emp04", "FW-0185", "320", 200, "滤芯更换");
const account = (await admin.page("accounts", "&keyword=emp07")).rows[0];
await admin.change("edit", {
  login: "emp07",
  version: account.version,
  title: account.title,
  enabled: "0",
});
await other.page("board", "", 401);
await admin.change(
  "edit",
  {
    login: "emp07",
    version: account.version,
    title: account.title,
    enabled: "1",
  },
  409,
);
await staff.change(
  "password",
  { old: pass("lead"), password: pass("emp01") },
  403,
);
await staff.change("password", { old: pass("emp01"), password: pass("emp01") });
await staff.page("board", "", 401);
console.log(
  "改密失效、退回、禁止自审、停用即时失效、旧版本拒绝通过。接口断言",
  count,
);
