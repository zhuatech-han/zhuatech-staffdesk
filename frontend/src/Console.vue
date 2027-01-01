<!-- 知华科技 · https://www.zhuatech.cn/ · 微信 zhuatech / zhuatech2 -->
<script setup>
import { ref, computed, onMounted } from "vue";
import Editor from "./Editor.vue";
import RecordDrawer from "./RecordDrawer.vue";
import StatusText from "./StatusText.vue";
import { roles, views, actions, labels, numeric, show } from "./views";
const me = ref(),
  kind = ref("board"),
  data = ref(),
  busy = ref(false),
  boot = ref(true),
  error = ref(""),
  note = ref(""),
  nav = ref(false),
  detail = ref(),
  editor = ref(),
  credentials = ref({}),
  draft = ref({}),
  table = ref();
const admin = computed(() => me.value?.role === "admin");
const menus = computed(() =>
  Object.keys(views).filter(
    (k) => admin.value || ["board", "entries"].includes(k),
  ),
);
const v = computed(() => views[kind.value]);
const monthly = computed(() => ["board", "entries"].includes(kind.value));
const columns = computed(() => [
  ...new Set([
    v.value.key,
    v.value.main,
    ...v.value.cols,
    ...(v.value.more || []),
  ]),
]);
let seq = 0,
  applied = {},
  month = "";
function reset(msg = "") {
  seq++;
  me.value = null;
  data.value = null;
  detail.value = null;
  editor.value = null;
  error.value = msg;
  busy.value = false;
  nav.value = false;
  month = "";
  note.value = "";
  credentials.value = {};
}
async function api(path, body) {
  let res;
  try {
    res = await fetch("/api/" + path, {
      method: body ? "POST" : "GET",
      headers: {
        "Content-Type": "application/json",
        "X-Staff": "1",
        "X-Account": me.value?.login || "",
      },
      body: JSON.stringify(body),
      signal: AbortSignal.timeout(15000),
    });
  } catch {
    throw Error(body ? "未确认提交结果，请先查询原记录" : "网络异常，请重试");
  }
  const payload = await res.json().catch(() => ({}));
  if (res.status === 401 && path !== "login")
    reset(path === "me" ? "" : "登录已失效，请重新登录");
  if (!res.ok)
    throw Error(
      payload.error ||
        (res.status === 429
          ? "请求过于频繁，请稍后重试"
          : "请求失败，请检查输入或重试"),
    );
  return payload;
}
async function login() {
  if (busy.value) return;
  busy.value = true;
  try {
    me.value = await api("login", credentials.value);
    credentials.value = {};
    await go("board");
  } catch (e) {
    error.value = e.message;
    busy.value = false;
  }
}
async function logout() {
  try {
    await api("logout", {});
    reset();
  } catch (e) {
    error.value = e.message;
  }
}
async function restore() {
  boot.value = true;
  try {
    me.value = await api("me");
    await go("board");
  } catch (e) {
    if (e.message !== "请重新登录") error.value = e.message;
  } finally {
    boot.value = false;
  }
}
async function load(params = applied) {
  applied = { ...params };
  const ticket = ++seq;
  busy.value = true;
  error.value = "";
  try {
    const payload = await api(
      "page?" + new URLSearchParams({ kind: kind.value, ...params }),
    );
    if (ticket !== seq) return;
    if (payload.account !== me.value.login) {
      reset("账号已切换，请重新登录");
      return;
    }
    data.value = payload;
    if (monthly.value) {
      month = payload.month;
      applied.month = month;
    }
    if (table.value && params.page !== undefined) table.value.scrollTop = 0;
  } catch (e) {
    if (ticket === seq) error.value = e.message;
  } finally {
    if (ticket === seq) busy.value = false;
  }
}
function go(k) {
  kind.value = k;
  nav.value = false;
  detail.value = null;
  data.value = null;
  note.value = "";
  draft.value = { keyword: "", state: "" };
  window.scrollTo(0, 0);
  return load({ month: monthly.value ? month : "" });
}
function search(clear = false) {
  if (clear) draft.value = { keyword: "", state: "" };
  note.value = "";
  load({ ...draft.value, month: monthly.value ? month : "", page: 1 });
}
function turn(n) {
  load({ ...applied, page: data.value.page + n });
  if (window.innerWidth <= 720) window.scrollTo(0, 0);
}
function open(action, record = {}) {
  editor.value = { action, record };
  note.value = "";
}
function saved(action) {
  editor.value = null;
  detail.value = null;
  note.value = "已保存";
  if (action === "password") {
    reset("密码已修改，请重新登录");
    return;
  }
  if (action === "open") {
    month = "";
    go("board");
    return;
  }
  return load();
}
function operations(r) {
  const d = data.value;
  if (kind.value === "accounts" && r.role_code !== "admin") return ["edit"];
  if (kind.value === "board" && admin.value && d.active === d.month)
    return ["plan"];
  if (kind.value === "entries" && me.value.role !== "staff" && d.active) {
    if (r.state === "待复核" && r.creator !== me.value.login)
      return ["approve", "reject"];
    if (r.state === "已通过" && Number(r.remaining) > 0) return ["refund"];
  }
  return [];
}
onMounted(restore);
</script>
<template>
  <header class="topbar">
    <button
      v-if="me"
      class="link menu-toggle"
      aria-label="菜单"
      @click="nav = !nav"
    >
      <i class="next-icon next-icon-menu next-medium" aria-hidden="true"></i>
    </button>
    <a
      class="brand"
      href="https://www.zhuatech.cn/"
      target="_blank"
      rel="noopener"
      >知华科技<span>员工绩效管理系统</span></a
    >
    <div class="spacer"></div>
    <template v-if="me"
      ><small
        >{{ me.title }}<span class="role"> · {{ roles[me.role] }}</span></small
      ><button class="link" :disabled="!data" @click="open('password')">
        修改密码</button
      ><button class="link" @click="logout">退出</button></template
    >
  </header>
  <main v-if="!me" class="login-page">
    <form v-if="!boot" class="login-form" @submit.prevent="login">
      <h1>员工绩效管理系统</h1>
      <label
        >账号<input
          v-model="credentials.login"
          autocomplete="username"
          required
          maxlength="32"
      /></label>
      <label
        >密码<input
          v-model="credentials.password"
          type="password"
          autocomplete="current-password"
          required
          maxlength="72"
      /></label>
      <p v-if="error" role="alert">{{ error }}</p>
      <button class="primary" :disabled="busy">登录</button>
    </form>
    <p v-else>正在加载…</p>
  </main>
  <template v-else>
    <div v-if="nav" class="shade" @click="nav = false"></div>
    <nav class="sidebar" :class="{ open: nav }">
      <h2>绩效管理</h2>
      <button
        v-for="k in menus"
        :key="k"
        :class="{ active: kind === k }"
        @click="go(k)"
      >
        {{ views[k].name }}
      </button>
    </nav>
    <main class="workspace">
      <div class="breadcrumb">
        <button class="link" @click="go('board')">工作台</button> / {{ v.name }}
      </div>
      <div class="heading">
        <h1>{{ v.name }}</h1>
        <template v-if="data && !error">
          <template v-if="monthly">
            <select
              v-if="data.months.length"
              aria-label="核算月份"
              :value="data.month"
              :disabled="busy"
              @change="
                month = $event.target.value;
                search(true);
              "
            >
              <option v-for="m in data.months" :key="m">{{ m }}</option>
            </select>
            <StatusText
              v-if="data.month"
              :text="data.month === data.active ? '进行中' : '已锁账'"
            />
          </template>
          <div class="spacer"></div>
          <button
            v-if="kind === 'accounts'"
            class="primary"
            @click="open('create')"
          >
            新增账号
          </button>
          <button v-if="kind === 'board'" @click="open('trial')">
            提成试算
          </button>
          <button
            v-if="['board', 'months'].includes(kind) && admin && !data.active"
            class="primary"
            @click="open('open')"
          >
            开账
          </button>
          <button
            v-if="
              kind === 'board' &&
              admin &&
              data.active &&
              data.active === data.month
            "
            class="primary"
            @click="open('close')"
          >
            结算锁账
          </button>
          <button
            v-if="kind === 'months' && data.active"
            class="primary"
            @click="
              month = data.active;
              go('board');
            "
          >
            核对本期
          </button>
          <button
            v-if="
              kind === 'entries' &&
              !admin &&
              data.active &&
              data.month === data.active &&
              data.people.length
            "
            class="primary"
            @click="open('sale')"
          >
            登记业绩
          </button>
        </template>
      </div>
      <p v-if="note" role="status">{{ note }}</p>
      <p v-if="error" role="alert">
        未能读取{{ v.name }}。{{ error }}
        <button class="link" @click="load()">重试</button>
      </p>
      <template v-else-if="data">
        <template v-if="monthly && data.month">
          <h2 class="scope">
            {{ admin ? "门店" : me.role === "staff" ? "本人" : me.team }}汇总
          </h2>
          <div class="metrics">
            <div v-for="k in ['target', 'net', 'fee', 'pending']" :key="k">
              {{ labels[k] }}<strong>{{ show(data.metrics, k) }}</strong>
            </div>
          </div>
        </template>
        <form class="filters" @submit.prevent="search()">
          <input
            v-model="draft.keyword"
            type="search"
            aria-label="关键词"
            maxlength="100"
            :placeholder="v.hint"
          />
          <select v-if="v.options" v-model="draft.state" aria-label="状态">
            <option value="">全部状态</option>
            <option v-for="o in v.options" :key="o">{{ o }}</option>
          </select>
          <button class="primary" :disabled="busy">查询</button
          ><button type="button" @click="search(true)">重置</button>
        </form>
        <div class="results" :aria-busy="busy">
          <div ref="table" class="desktop-record-table">
            <table>
              <thead>
                <tr>
                  <th>
                    {{ labels[v.main]
                    }}<template v-if="v.main !== v.key">
                      / {{ labels[v.key] }}</template
                    >
                  </th>
                  <th
                    v-for="k in v.cols"
                    :key="k"
                    :class="{ money: numeric.includes(k) }"
                  >
                    {{ labels[k] }}
                  </th>
                  <th>操作</th>
                </tr>
              </thead>
              <tbody>
                <tr v-for="r in data.rows" :key="r[v.key]">
                  <td>
                    <button class="link name" @click="detail = r">
                      {{ show(r, v.main) }}</button
                    ><small v-if="v.key !== v.main" class="code-line">{{
                      r[v.key]
                    }}</small>
                  </td>
                  <td
                    v-for="k in v.cols"
                    :key="k"
                    :class="{ money: numeric.includes(k) }"
                  >
                    <StatusText v-if="k === 'state'" :text="r.state" />
                    <template v-else-if="k === 'progress' && r.progress != null"
                      ><div class="attain">
                        <span class="track"
                          ><span
                            :style="{
                              width:
                                Math.max(0, Math.min(100, Number(r.progress))) +
                                '%',
                            }"
                          ></span></span
                        ><span>{{ show(r, k) }}</span>
                      </div></template
                    >
                    <template v-else>{{ show(r, k) }}</template>
                  </td>
                  <td>
                    <div class="row-actions">
                      <button class="link" @click="detail = r">查看</button
                      ><button
                        v-for="op in operations(r)"
                        :key="op"
                        class="link"
                        @click="open(op, r)"
                      >
                        {{ actions[op] }}
                      </button>
                    </div>
                  </td>
                </tr>
              </tbody>
            </table>
          </div>
          <div class="mobile-record-list">
            <article v-for="r in data.rows" :key="r[v.key]">
              <div class="mobile-record-heading">
                <button class="link name" @click="detail = r">
                  {{ show(r, v.main) }}</button
                ><StatusText v-if="r.state" :text="r.state" /><span
                  v-if="kind === 'board'"
                  >达成 {{ show(r, "progress") }}</span
                >
              </div>
              <small v-if="v.key !== v.main" class="code-line">{{
                r[v.key]
              }}</small>
              <p class="facts">
                <span
                  v-for="k in v.cols.filter(
                    (k) => !['state', 'progress'].includes(k) && r[k] != null,
                  )"
                  :key="k"
                  >{{ labels[k].replace("（元）", "") }} {{ show(r, k) }}</span
                >
              </p>
              <div class="row-actions">
                <button class="link" @click="detail = r">查看</button
                ><button
                  v-for="op in operations(r)"
                  :key="op"
                  class="link"
                  @click="open(op, r)"
                >
                  {{ actions[op] }}
                </button>
              </div>
            </article>
          </div>
          <p v-if="!data.total && !busy" class="empty">
            <template v-if="applied.keyword || applied.state"
              >无匹配记录
              <button class="link" @click="search(true)">
                重置条件
              </button></template
            ><template v-else>{{
              monthly && !data.month ? "尚未开账" : "暂无记录"
            }}</template>
          </p>
          <div v-if="data.total" class="pager">
            共 {{ data.total }} 条<button
              :disabled="busy || data.page === 1"
              @click="turn(-1)"
            >
              上一页</button
            ><span aria-current="page"
              >{{ data.page }} / {{ Math.ceil(data.total / 10) }}</span
            ><button
              :disabled="busy || data.page * 10 >= data.total"
              @click="turn(1)"
            >
              下一页
            </button>
          </div>
          <p v-if="busy" class="loading" role="status">正在加载…</p>
        </div>
      </template>
      <p v-else role="status">正在加载…</p>
      <footer class="app-footer">
        上海如静知华信息科技有限公司 ·
        <a href="https://www.zhuatech.cn/" target="_blank" rel="noopener"
          >知华科技</a
        >
      </footer>
    </main>
    <RecordDrawer
      v-if="detail"
      :title="show(detail, v.main)"
      :person="kind === 'accounts'"
      @close="detail = null"
    >
      <div class="detail-context">
        {{ v.name }}<StatusText v-if="detail.state" :text="detail.state" />
      </div>
      <div class="detail-meta">
        {{ monthly ? data.month + " · " : "" }}{{ detail[v.key] }}
      </div>
      <div class="action-bar">
        <button
          v-for="(op, i) in operations(detail)"
          :key="op"
          :class="{ primary: i === 0 }"
          @click="open(op, detail)"
        >
          {{ actions[op] }}
        </button>
      </div>
      <div class="details-grid">
        <template v-for="k in columns" :key="k"
          ><div class="muted">{{ labels[k] }}</div>
          <div>{{ show(detail, k) }}</div></template
        >
      </div>
    </RecordDrawer>
    <Editor
      v-if="editor"
      v-bind="editor"
      :data="data"
      :api="api"
      @cancel="editor = null"
      @saved="saved"
    />
  </template>
</template>
