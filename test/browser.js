// 知华科技 · https://www.zhuatech.cn/ · 微信 zhuatech / zhuatech2
import { chromium } from "playwright";
import assert from "node:assert/strict";
import { base, pass } from "./helpers.js";
import { mkdirSync } from "node:fs";
const out = "review/v3/screens";
mkdirSync(out, { recursive: true });
const browser = await chromium.launch({
  channel: process.env.CHANNEL || "msedge",
  headless: true,
});
const page = await browser.newPage({
  viewport: { width: 1440, height: 900 },
  locale: "zh-CN",
  timezoneId: "Asia/Shanghai",
});
page.setDefaultTimeout(5000);
const issues = [];
page.on("pageerror", (err) => issues.push(err.message));
const sel = (s) => page.locator(s);
const btn = (n, parent = page) =>
  parent.getByRole("button", { name: n, exact: true });
const click = (n, p) => btn(n, p).click();
const field = (n) => page.getByLabel(n, { exact: true });
const shot = async (n) => {
  await page.evaluate(() => document.fonts.ready);
  await page.screenshot({
    path: out + "/" + n + ".png",
    animations: "disabled",
  });
};
let width = 1440;
async function fit() {
  const size = await page.evaluate(() =>
    [
      document.documentElement,
      ...document.querySelectorAll(
        "dialog[open],.editor-body,.topbar,.mobile-record-list",
      ),
    ]
      .filter((e) => e.scrollWidth > e.clientWidth + 1)
      .map((e) => [e.className, e.scrollWidth, e.clientWidth]),
  );
  assert.deepEqual(size, [], width + "px 页面溢出 " + JSON.stringify(size));
}
async function go(n) {
  if (width <= 720) await click("菜单");
  await click(n, sel("nav"));
  await sel(".filters").waitFor();
  await fit();
}
async function login(name) {
  await field("账号").fill(name);
  await field("密码").fill(pass(name));
  await click("登录");
  await sel(".metrics").waitFor();
}
async function find(key) {
  await sel('.results[aria-busy="false"]').waitFor();
  await field("关键词").fill(key);
  await field("关键词").press("Enter");
  await sel('.results[aria-busy="false"]').waitFor();
}
const row = () => sel(width <= 720 ? "article" : "tbody tr").first();
const resize = async (w, h) => {
  width = w;
  await page.setViewportSize({ width: w, height: h });
};
const esc = () => page.keyboard.press("Escape");
try {
  await page.goto(base);
  await field("账号").waitFor();
  await shot("login");
  await login("admin");
  for (const [w, h] of [
    [1440, 900],
    [1366, 768],
    [721, 900],
    [720, 900],
    [421, 840],
    [420, 840],
    [390, 844],
    [360, 800],
    [320, 700],
  ]) {
    await resize(w, h);
    await go("员工账号");
    assert.equal(await sel(".desktop-record-table").isVisible(), width > 720);
    await click("下一页");
    await page.getByText("2 / 2", { exact: true }).waitFor();
    await find("emp02");
    await page.getByText("共 1 条", { exact: false }).first().waitFor();
    await fit();
    await shot("list-" + w);
    await click("查看", row());
    await sel(".record-drawer").waitFor();
    await fit();
    await shot("detail-" + w);
    await click("编辑账号", sel(".record-drawer"));
    await sel(".editor").waitFor();
    await fit();
    await shot("edit-" + w);
    await esc();
    await sel(".editor").waitFor({ state: "hidden" });
    assert(await sel(".record-drawer").isVisible());
    await esc();
    await sel(".record-drawer").waitFor({ state: "hidden" });
    assert.equal(await field("关键词").inputValue(), "emp02");
    console.log(w + "×" + h, "列表、分页、搜索、详情、编辑、Esc、滚动宽度通过");
  }
  await resize(1440, 900);
  await click("重置");
  await sel("tbody tr").nth(9).waitFor();
  await shot("accounts");
  await click("下一页");
  await page.getByText("2 / 2", { exact: true }).waitFor();
  await click("编辑账号", row());
  await field("姓名").fill("顾宁");
  await page.route(
    "**/api/change",
    (r) => r.fulfill({ status: 409, json: { error: "账号已变更，请刷新" } }),
    { times: 1 },
  );
  await click("提交");
  await sel(".editor [role=alert]").waitFor();
  assert.equal(await field("姓名").inputValue(), "顾宁");
  let saves = 0;
  page.on("request", (r) => {
    if (r.url().endsWith("/change")) saves++;
  });
  await btn("提交").evaluate((e) => {
    e.click();
    e.click();
  });
  await sel(".editor").waitFor({ state: "hidden" });
  await page.getByText("2 / 2", { exact: true }).waitFor();
  await btn("顾宁", row()).waitFor();
  assert.equal(saves, 1);
  await page.route("**/api/page?*", (r) => r.abort(), { times: 1 });
  await click("查询");
  await btn("重试").waitFor();
  await click("重试");
  await sel(".results").waitFor();
  await find("无此姓名");
  await btn("重置条件").waitFor();
  await click("重置条件");
  await go("员工看板");
  await page.mouse.move(1, 1);
  await shot("board");
  await click("设置目标与比例", row());
  await shot("plan");
  await click("取消");
  await click("提成试算");
  await field("业绩金额（元）").fill("1299.96");
  await field("提成比例（%）").fill("12.50");
  await click("试算");
  await page.getByText("预计提成 162.50 元").waitFor();
  await shot("trial");
  await click("取消");
  await click("结算锁账");
  await shot("lock");
  await click("确认锁账");
  await page.getByText("仍有待复核业绩").waitFor();
  await click("取消");
  await go("业绩明细");
  await shot("entries");
  await find("FW-0184");
  await click("查看", row());
  await shot("review");
  await esc();
  await field("核算月份").selectOption("2026-12");
  await btn("冲销", row()).waitFor();
  await click("冲销", row());
  await shot("refund");
  await click("取消");
  await go("周期结算");
  await shot("months");
  await go("操作日志");
  await shot("audit");
  await resize(390, 844);
  await click("退出");
  await login("emp01");
  await shot("mine");
  await go("业绩明细");
  await shot("phone");
  await click("登记业绩");
  await field("业务单号").fill("WX-0128");
  await field("业绩金额（元）").fill("680.50");
  await field("业务摘要").fill("春季养护");
  await fit();
  await shot("sale");
  await click("提交");
  await sel(".editor").waitFor({ state: "hidden" });
  await find("WX-0128");
  await click("查看", row());
  await fit();
  await shot("receipt");
  await esc();
  await click("退出");
  await login("lead");
  await shot("team");
  await go("业绩明细");
  await find("WX-0128");
  await click("复核通过", row());
  await fit();
  await shot("approve");
  await click("提交");
  await sel(".editor").waitFor({ state: "hidden" });
  await row().getByText("已通过").waitFor();
  await page.context().clearCookies();
  await click("查询");
  await field("账号").waitFor();
  assert.equal(await sel("tbody").count(), 0);
  assert.deepEqual(issues, []);
  console.log(
    "编辑失败保留、双提交、重试、试算、锁账拦截、员工登记、主管复核、失效清屏通过",
  );
} catch (e) {
  await shot("failure");
  console.log(issues);
  throw e;
} finally {
  await browser.close();
}
