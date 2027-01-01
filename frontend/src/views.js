// 知华科技 · https://www.zhuatech.cn/ · 微信 zhuatech / zhuatech2
export const roles = { admin: "管理员", manager: "主管", staff: "员工" };
export const labels = {
  login: "账号",
  title: "姓名",
  team: "团队",
  role_code: "岗位",
  state: "状态",
  ym: "核算月份",
  target: "目标（元）",
  rate: "提成比例",
  net: "净业绩（元）",
  fee: "提成（元）",
  progress: "达成率",
  pending: "待复核",
  code: "单号",
  memo: "业务摘要",
  amount: "金额（元）",
  creator: "登记人",
  created: "登记时间",
  reviewer: "复核人",
  reviewed: "复核时间",
  reason: "退回原因",
  origin: "原单",
  remaining: "可冲余额（元）",
  closed_by: "结算人",
  closed_at: "结算时间",
  id: "序号",
  actor: "操作人",
  subject: "操作对象",
  event_name: "操作",
  detail: "记录",
  happened: "操作时间",
};
export const views = {
  board: {
    name: "员工看板",
    main: "title",
    key: "login",
    cols: ["team", "target", "net", "progress", "rate", "fee", "pending"],
    hint: "姓名、账号或团队",
  },
  entries: {
    name: "业绩明细",
    main: "memo",
    key: "code",
    cols: ["state", "title", "amount", "rate", "fee", "origin", "created"],
    more: [
      "ym",
      "login",
      "team",
      "creator",
      "reviewer",
      "reviewed",
      "reason",
      "remaining",
    ],
    options: ["待复核", "已通过", "已退回", "已冲销"],
    hint: "单号、摘要、员工或团队",
  },
  months: {
    name: "周期结算",
    main: "ym",
    key: "ym",
    cols: ["state", "net", "fee", "closed_by", "closed_at"],
    options: ["进行中", "已锁账"],
    hint: "核算月份或结算人",
  },
  accounts: {
    name: "员工账号",
    main: "title",
    key: "login",
    cols: ["state", "team", "role_code"],
    options: ["启用", "停用"],
    hint: "姓名、账号或团队",
  },
  audit: {
    name: "操作日志",
    main: "event_name",
    key: "id",
    cols: ["actor", "subject", "detail", "happened"],
    hint: "操作人、动作、对象或记录",
  },
};
export const actions = {
  password: "修改密码",
  create: "新增账号",
  edit: "编辑账号",
  plan: "设置目标与比例",
  sale: "登记业绩",
  approve: "复核通过",
  reject: "退回",
  refund: "冲销",
  close: "结算锁账",
  open: "开账",
  trial: "提成试算",
};
export const numeric = [
  "target",
  "net",
  "amount",
  "fee",
  "rate",
  "progress",
  "pending",
  "remaining",
];
export function show(r, k) {
  const v = r[k];
  if (v == null) return "—";
  if (k === "role_code") return roles[v];
  if (["created", "reviewed", "closed_at", "happened"].includes(k))
    return String(v).replace("T", " ").slice(0, 19);
  if (k === "rate" || k === "progress") return v + "%";
  if (numeric.includes(k) && k !== "pending")
    return new Intl.NumberFormat("zh-CN", {
      minimumFractionDigits: 2,
      maximumFractionDigits: 2,
    }).format(String(v));
  return v;
}
