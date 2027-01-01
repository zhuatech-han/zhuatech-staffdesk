<!-- 知华科技 · https://www.zhuatech.cn/ · 微信 zhuatech / zhuatech2 -->
<script setup>
import { ref, onMounted, computed } from "vue";
import { actions, show } from "./views";
const props = defineProps({
  action: { type: String, required: true },
  record: { type: Object, required: true },
  data: { type: Object, required: true },
  api: { type: Function, required: true },
});
const emit = defineEmits(["cancel", "saved"]);
const panel = ref(),
  busy = ref(false),
  error = ref(""),
  result = ref("");
const r = props.record,
  d = props.data;
const last = d.months[0];
const next = last
  ? new Date(Date.UTC(Number(last.slice(0, 4)), Number(last.slice(5)), 1))
      .toISOString()
      .slice(0, 7)
  : d.today.slice(0, 7);
const f = ref({
  action: props.action,
  ym: props.action === "open" ? next : d.active,
  revision: d.revision,
  login: r.login || d.people?.[0]?.login || "",
  version: r.version,
  title: r.title,
  role: "staff",
  enabled: r.state === "停用" ? "0" : "1",
  rate: r.rate,
  target: r.target,
  code: props.action === "refund" ? "" : r.code,
  origin: props.action === "refund" ? r.code : undefined,
});
const summary = computed(
  () =>
    ({
      edit: r.login + " · " + r.team,
      plan: d.month + " · " + r.title + " · " + r.login,
      sale: d.active,
      approve: r.code + " · " + r.title + " · " + show(r, "amount") + " 元",
      reject: r.code + " · " + r.title,
      refund:
        "原单 " +
        r.code +
        " · 可冲 " +
        show(r, "remaining") +
        " 元 · 计入 " +
        d.active,
      close:
        d.active +
        " · 净业绩 " +
        show(d.metrics || {}, "net") +
        " 元 · 提成 " +
        show(d.metrics || {}, "fee") +
        " 元。锁账后不可修改或再次结算。",
    })[props.action],
);
async function submit() {
  if (busy.value) return;
  busy.value = true;
  error.value = "";
  try {
    if (props.action === "trial") {
      const res = await props.api(
        "trial?" +
          new URLSearchParams({ amount: f.value.amount, rate: f.value.rate }),
      );
      result.value = res.fee;
      return;
    }
    await props.api("change", f.value);
    emit("saved", props.action);
  } catch (e) {
    error.value = e.message;
  } finally {
    busy.value = false;
  }
}
onMounted(() => panel.value.showModal());
</script>
<template>
  <dialog
    ref="panel"
    class="editor"
    aria-labelledby="edit-title"
    @cancel.prevent="!busy && emit('cancel')"
  >
    <form @submit.prevent="submit" @input="result = ''">
      <h2 id="edit-title">
        {{ actions[action]
        }}<button
          type="button"
          class="link close"
          aria-label="关闭编辑"
          :disabled="busy"
          @click="emit('cancel')"
        >
          <i
            class="next-icon next-icon-close next-medium"
            aria-hidden="true"
          ></i>
        </button>
      </h2>
      <div class="editor-body">
        <p v-if="summary" class="summary">{{ summary }}</p>
        <label v-if="action === 'open'"
          ><span>核算月份</span
          ><input
            v-model="f.ym"
            type="month"
            min="2000-01"
            max="2099-12"
            :readonly="!!last"
            required
        /></label>
        <label v-if="action === 'create'"
          ><span>账号</span
          ><input
            v-model="f.login"
            required
            maxlength="32"
            autocomplete="off"
            placeholder="小写字母开头，3–32 位"
        /></label>
        <label v-if="['create', 'edit'].includes(action)"
          ><span>姓名</span><input v-model="f.title" required maxlength="48"
        /></label>
        <template v-if="action === 'create'">
          <label
            ><span>团队</span><input v-model="f.team" required maxlength="32"
          /></label>
          <label
            ><span>岗位</span
            ><select v-model="f.role" required>
              <option value="staff">员工</option>
              <option value="manager">主管</option>
            </select></label
          >
        </template>
        <label v-if="action === 'edit'"
          ><span>账号状态</span
          ><select v-model="f.enabled">
            <option value="1">启用</option>
            <option value="0">停用</option>
          </select></label
        >
        <p v-if="action === 'edit' && f.enabled === '0'" class="summary">
          停用后该账号将无法登录
        </p>
        <label v-if="action === 'password'"
          ><span>当前密码</span
          ><input
            v-model="f.old"
            required
            type="password"
            autocomplete="current-password"
        /></label>
        <label v-if="['password', 'edit', 'create'].includes(action)"
          ><span>{{ action === "create" ? "初始密码" : "新密码" }}</span
          ><input
            v-model="f.password"
            type="password"
            minlength="12"
            maxlength="72"
            autocomplete="new-password"
            :required="action !== 'edit'"
            :placeholder="
              action === 'edit' ? '留空保留原密码' : '至少 12 个字符'
            "
        /></label>
        <label v-if="action === 'sale'"
          ><span>员工</span
          ><select v-model="f.login" required>
            <option v-for="p in d.people" :key="p.login" :value="p.login">
              {{ p.title }} · {{ p.login }} · {{ p.team }}
            </option>
          </select></label
        >
        <label v-if="['sale', 'refund'].includes(action)"
          ><span>{{ action === "sale" ? "业务单号" : "退款单号" }}</span
          ><input v-model="f.code" required maxlength="48"
        /></label>
        <label v-if="['sale', 'refund', 'trial'].includes(action)"
          ><span>{{
            action === "refund" ? "冲销金额（元）" : "业绩金额（元）"
          }}</span
          ><input
            v-model="f.amount"
            required
            inputmode="decimal"
            maxlength="13"
        /></label>
        <label v-if="['sale', 'refund'].includes(action)"
          ><span>{{ action === "sale" ? "业务摘要" : "冲销原因" }}</span
          ><input v-model="f.memo" required maxlength="120"
        /></label>
        <label v-if="action === 'reject'"
          ><span>退回原因</span
          ><input v-model="f.reason" required maxlength="120"
        /></label>
        <label v-if="action === 'plan'"
          ><span>月目标（元）</span
          ><input
            v-model="f.target"
            required
            inputmode="decimal"
            maxlength="13"
        /></label>
        <label v-if="['plan', 'trial'].includes(action)"
          ><span>提成比例（%）</span
          ><input v-model="f.rate" required inputmode="decimal" maxlength="6"
        /></label>
        <p v-if="action === 'plan'" class="summary muted">
          比例仅用于新登记的业绩
        </p>
        <p v-if="result" role="status">预计提成 {{ result }} 元</p>
        <p v-if="error" role="alert">{{ error }}</p>
      </div>
      <div class="bar">
        <button class="primary" :disabled="busy">
          {{
            action === "trial"
              ? "试算"
              : action === "close"
                ? "确认锁账"
                : action === "refund"
                  ? "确认冲销"
                  : "提交"
          }}</button
        ><button type="button" :disabled="busy" @click="emit('cancel')">
          取消
        </button>
      </div>
    </form>
  </dialog>
</template>
