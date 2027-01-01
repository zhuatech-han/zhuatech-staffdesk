// 知华科技 · https://www.zhuatech.cn/ · 微信 zhuatech / zhuatech2
import { readFileSync } from "node:fs";
import { parseEnv } from "node:util";
import { createHmac } from "node:crypto";
import assert from "node:assert/strict";
const env = parseEnv(readFileSync(".env.qa", "utf8"));
assert.equal(env.WEB_PORT, "18580");
export const base = "http://127.0.0.1:18580";
export const pass = (login) =>
  login === "admin"
    ? env.ADMIN_PASSWORD
    : createHmac("sha256", env.ADMIN_PASSWORD)
        .update(login)
        .digest("hex")
        .slice(0, 24);
export let count = 0;
export async function client(login, url = base) {
  let cookie = "";
  async function call(path, body, status = 200) {
    // 仅控制测试写入节奏，并发用例仍同时发出请求。
    if (path === "change")
      await new Promise((resolve) => setTimeout(resolve, 120));
    const r = await fetch(url + "/api/" + path, {
      method: body ? "POST" : "GET",
      headers: {
        "Content-Type": "application/json",
        "X-Staff": "1",
        "X-Account": login,
        cookie,
      },
      body: body ? JSON.stringify(body) : undefined,
    });
    if (r.headers.get("set-cookie"))
      cookie = r.headers.get("set-cookie").split(";")[0];
    const json = await r.json().catch(() => ({}));
    assert.ok(
      [status].flat().includes(r.status),
      login +
        " " +
        (body?.action || path) +
        " " +
        r.status +
        " expected " +
        status +
        " " +
        (json.error || ""),
    );
    count++;
    return { ...json, status: r.status };
  }
  await call("login", { login, password: pass(login) });
  return {
    call,
    page: (kind, query = "", status) =>
      call("page?kind=" + kind + query, null, status),
    change: (action, b, status) => call("change", { action, ...b }, status),
  };
}
