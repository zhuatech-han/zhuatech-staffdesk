// 知华科技 · https://www.zhuatech.cn/ · 微信 zhuatech / zhuatech2
import { client } from "./helpers.js";
import assert from "node:assert/strict";
const a = await client("admin"),
  b = await client("admin", "http://127.0.0.1:18680");
for (const kind of ["accounts", "months", "board", "entries"]) {
  for (const month of ["2026-12", "2027-01"]) {
    const query = "&month=" + month;
    const source = await a.page(kind, query);
    for (let i = 1; i <= Math.max(1, Math.ceil(source.total / 10)); i++) {
      const q = query + "&page=" + i;
      assert.deepEqual(await a.page(kind, q), await b.page(kind, q));
    }
    console.log(month, kind, source.total, "全部记录一致");
  }
}
const q = "&keyword=" + encodeURIComponent("结算锁账");
assert.deepEqual(await a.page("audit", q), await b.page("audit", q));
console.log("登录、目录、结算快照、锁账审计、业绩和提成一致");
