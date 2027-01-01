// 知华科技 · https://www.zhuatech.cn/ · 微信 zhuatech / zhuatech2
package cn.zhuatech.staffdesk;

import static cn.zhuatech.staffdesk.Money.*;
import static org.springframework.http.HttpStatus.*;

import jakarta.servlet.http.*;
import java.math.*;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
public class Ledger {
  final JdbcTemplate db;
  final BCryptPasswordEncoder passwords;
  final String dummy;

  Ledger(JdbcTemplate db, BCryptPasswordEncoder passwords) {
    this.db = db;
    this.passwords = passwords;
    dummy = passwords.encode(UUID.randomUUID().toString());
  }

  static LocalDateTime now() {
    return LocalDateTime.now(ZoneId.of("Asia/Shanghai")).withNano(0);
  }

  static void require(boolean ok, String error) {
    if (!ok) throw new ResponseStatusException(BAD_REQUEST, error);
  }

  static void allow(boolean ok) {
    if (!ok) throw new ResponseStatusException(FORBIDDEN, "无此操作权限");
  }

  static void check(boolean ok, String error) {
    if (!ok) throw new ResponseStatusException(CONFLICT, error);
  }

  static String field(Map<String, String> b, String key, int length) {
    String s = Objects.toString(b.get(key), "").strip();
    require(
        !s.isBlank() && s.length() <= length && s.chars().noneMatch(Character::isISOControl),
        "请检查必填项和长度");
    return s;
  }

  static String code(Map<String, String> b) {
    String s = field(b, "code", 48);
    require(s.matches("[A-Za-z0-9_-]{1,48}"), "单号仅限字母、数字、横线或下划线");
    return s.toUpperCase(Locale.ROOT);
  }

  static String ym(String s) {
    require(s != null && s.matches("20[0-9]{2}-(0[1-9]|1[0-2])"), "月份须在 2000-01 至 2099-12 之间");
    return s;
  }

  static String secret(Map<String, String> b) {
    String p = field(b, "password", 72);
    require(
        p.length() >= 12 && p.getBytes(java.nio.charset.StandardCharsets.UTF_8).length <= 72,
        "密码至少 12 个字符，最多 72 字节");
    return p;
  }

  record User(String login, String title, String team, String role, int version) {
    boolean admin() {
      return role.equals("admin");
    }

    boolean staff() {
      return role.equals("staff");
    }

    boolean sees(String owner, String group) {
      return admin() || (staff() ? login.equals(owner) : team.equals(group));
    }
  }

  User user(String login) {
    return db
        .query(
            "select * from sd_account where login=? and enabled=1",
            (r, i) ->
                new User(
                    r.getString("login"),
                    r.getString("title"),
                    r.getString("team"),
                    r.getString("role_code"),
                    r.getInt("version")),
            login)
        .stream()
        .findFirst()
        .orElse(null);
  }

  User current(HttpServletRequest req) {
    var h = req.getSession(false);
    User u = h == null ? null : user((String) h.getAttribute("login"));
    if (u == null || !Objects.equals(h.getAttribute("version"), u.version))
      throw new ResponseStatusException(UNAUTHORIZED, "请重新登录");
    if (!"GET".equals(req.getMethod())) allow(u.login.equals(req.getHeader("X-Account")));
    return u;
  }

  void audit(User u, String action, String obj, String details) {
    db.update(
        "insert into sd_audit(actor,event_name,subject,detail,happened) values(?,?,?,?,?)",
        u.login,
        action,
        obj,
        details,
        now());
  }

  @PostMapping("/login")
  Object login(@RequestBody Map<String, String> b, HttpServletRequest req) {
    var name = field(b, "login", 32);
    var pass = field(b, "password", 72);
    require(pass.getBytes(java.nio.charset.StandardCharsets.UTF_8).length <= 72, "密码过长");
    var u = user(name);
    var hash =
        u == null
            ? dummy
            : db.queryForObject("select pwd from sd_account where login=?", String.class, name);
    if (!passwords.matches(pass, hash) || u == null)
      throw new ResponseStatusException(UNAUTHORIZED, "账号或密码不正确");
    if (req.getSession(false) != null) req.getSession().invalidate();
    var h = req.getSession(true);
    h.setAttribute("login", u.login);
    h.setAttribute("version", u.version);
    audit(u, "登录", u.login, "成功");
    return u;
  }

  @PostMapping("/logout")
  Object logout(HttpServletRequest req) {
    var h = req.getSession(false);
    if (h != null) h.invalidate();
    return Map.of("ok", true);
  }

  @GetMapping("/me")
  Object me(HttpServletRequest req) {
    return current(req);
  }

  long revision() {
    return db.queryForObject("select revision from sd_store where id=1", Long.class);
  }

  String latest() {
    return db.queryForObject("select coalesce(max(ym),'') from sd_month", String.class);
  }

  String active() {
    return db.queryForObject(
        "select coalesce(max(ym),'') from sd_month where closed_at is null", String.class);
  }

  @GetMapping("/trial")
  Object trial(@RequestParam String amount, @RequestParam String rate, HttpServletRequest req) {
    current(req);
    return Map.of("fee", fee(parse(amount, false), parse(rate, true)).toPlainString());
  }

  @PostMapping("/change")
  @Transactional
  public Object change(@RequestBody Map<String, String> b, HttpServletRequest req) {
    // 同一门店的变更按事务串行。检查当前权限、窗口和原单均在锁内执行。
    db.queryForObject("select revision from sd_store where id=1 for update", Long.class);
    var u = current(req);
    String action = field(b, "action", 24);
    String m = active();
    switch (action) {
      case "password" -> {
        var old = field(b, "old", 72);
        allow(
            old.getBytes(java.nio.charset.StandardCharsets.UTF_8).length <= 72
                && passwords.matches(
                    old,
                    db.queryForObject(
                        "select pwd from sd_account where login=?", String.class, u.login)));
        db.update(
            "update sd_account set pwd=?,version=version+1 where login=?",
            passwords.encode(secret(b)),
            u.login);
        audit(u, "修改密码", u.login, "成功");
      }
      case "create" -> {
        allow(u.admin());
        String name = field(b, "login", 32),
            title = field(b, "title", 48),
            team = field(b, "team", 32),
            role = field(b, "role", 12);
        require(name.matches("[a-z][a-z0-9._-]{2,31}"), "账号须由小写字母开头，限 3–32 位小写字母、数字、点、下划线或横线");
        require(Set.of("staff", "manager").contains(role), "岗位无效");
        db.update(
            "insert into sd_account(login,title,team,role_code,pwd,enabled) values(?,?,?,?,?,1)",
            name,
            title,
            team,
            role,
            passwords.encode(secret(b)));
        if (!m.isEmpty() && role.equals("staff"))
          db.update("insert into sd_plan(ym,login) values(?,?)", m, name);
        audit(u, "新增账号", name, title + " · " + team + " · " + role);
      }
      case "edit" -> {
        allow(u.admin());
        var name = field(b, "login", 32);
        var title = field(b, "title", 48);
        var enabled = field(b, "enabled", 1);
        require(Set.of("1", "0").contains(enabled), "状态无效");
        var pwd =
            Objects.toString(b.get("password"), "").isBlank() ? null : passwords.encode(secret(b));
        check(
            db.update(
                    "update sd_account set title=?,enabled=?,pwd=coalesce(?,pwd),version=version+1 where login=? and role_code<>'admin' and version=?",
                    title,
                    enabled,
                    pwd,
                    name,
                    Integer.parseInt(field(b, "version", 9)))
                == 1,
            "账号已变更，请刷新");
        audit(
            u,
            "编辑账号",
            name,
            title + " · " + (enabled.equals("1") ? "启用" : "停用") + (pwd == null ? "" : " · 已重设密码"));
      }
      case "open" -> {
        allow(u.admin());
        String next = ym(b.get("ym"));
        var prev = latest();
        check(m.isEmpty(), "请先结算当前月份");
        check(
            prev.isEmpty() || YearMonth.parse(prev).plusMonths(1).toString().equals(next),
            "请按月连续开账");
        db.update("insert into sd_month(ym) values(?)", next);
        db.update(
            "insert into sd_plan(ym,login,target,rate) select ?,a.login,coalesce(p.target,0),coalesce(p.rate,0) from sd_account a left join sd_plan p on a.login=p.login and p.ym=? where a.role_code='staff'",
            next,
            prev);
        audit(u, "开账", next, "成功");
      }
      default -> {
        check(!m.isEmpty() && m.equals(b.get("ym")), "月份已锁账或尚未开账");
        switch (action) {
          case "plan" -> {
            allow(u.admin());
            String owner = field(b, "login", 32);
            var target = parse(b.get("target"), false);
            var rate = parse(b.get("rate"), true);
            check(field(b, "revision", 20).equals("" + revision()), "数据已变更，请重新查询");
            check(
                db.update(
                        "update sd_plan set target=?,rate=? where ym=? and login=?",
                        target,
                        rate,
                        m,
                        owner)
                    == 1,
                "员工不存在");
            audit(u, "设置目标与比例", owner, m + " · " + target + " 元 · " + rate + "%");
          }
          case "sale" -> {
            String owner = field(b, "login", 32);
            var emp = user(owner);
            allow(!u.admin() && emp != null && emp.staff() && u.sees(emp.login, emp.team));
            var rate =
                db.queryForObject(
                    "select rate from sd_plan where ym=? and login=?", BigDecimal.class, m, owner);
            var amount = parse(b.get("amount"), false);
            require(amount.signum() > 0, "业绩金额必须大于零");
            String id = code(b);
            db.update(
                "insert into sd_entry(code,ym,login,memo,amount,rate,fee,state,creator,created) values(?,?,?,?,?,?,?,'待复核',?,?)",
                id,
                m,
                emp.login,
                field(b, "memo", 120),
                amount,
                rate,
                fee(amount, rate),
                u.login,
                now());
            audit(u, "登记业绩", id, m + " · " + owner + " · " + amount + " 元");
          }
          case "approve", "reject" -> {
            allow(!u.staff());
            String id = code(b);
            var r = entry(u, id);
            check(m.equals(r.get("ym")) && "待复核".equals(r.get("state")), "仅可复核当月待复核记录");
            allow(!u.login.equals(r.get("creator")));
            boolean ok = action.equals("approve");
            String reason = ok ? null : field(b, "reason", 120);
            db.update(
                "update sd_entry set state=?,reviewer=?,reviewed=?,reason=? where code=?",
                ok ? "已通过" : "已退回",
                u.login,
                now(),
                reason,
                id);
            audit(u, ok ? "复核通过" : "退回业绩", id, ok ? m : reason);
          }
          case "refund" -> {
            allow(!u.staff());
            String id = code(b);
            var r = entry(u, field(b, "origin", 48));
            check("已通过".equals(r.get("state")), "仅可冲销已通过的业绩");
            var origin = r.get("code");
            var done =
                db.queryForObject(
                    "select coalesce(-sum(amount),0) from sd_entry where origin=?",
                    BigDecimal.class,
                    origin);
            var amount = parse(b.get("amount"), false);
            var rate = (BigDecimal) r.get("rate");
            check(
                amount.signum() > 0
                    && done.add(amount).compareTo((BigDecimal) r.get("amount")) <= 0,
                "冲销金额须大于零且不超过原单余额");
            var offset = adjustment(done, amount, rate);
            db.update(
                "insert into sd_entry(code,ym,login,memo,amount,rate,fee,state,origin,creator,created) values(?,?,?,?,?,?,?,'已冲销',?,?,?)",
                id,
                m,
                r.get("login"),
                field(b, "memo", 120),
                amount.negate(),
                rate,
                offset,
                origin,
                u.login,
                now());
            audit(u, "冲销", id, m + " · 原单 " + origin + " · -" + amount + " 元 · 提成 " + offset);
          }
          case "close" -> {
            allow(u.admin());
            check(field(b, "revision", 20).equals("" + revision()), "数据已变更，请刷新后再结算");
            check(
                db.queryForObject(
                        "select count(*) from sd_entry where ym=? and state='待复核'", Long.class, m)
                    == 0,
                "仍有待复核业绩");
            var totals =
                db.queryForMap(
                    "select coalesce(sum(amount),0) net, coalesce(sum(fee),0) fee from sd_entry where ym=? and state in ('已通过','已冲销')",
                    m);
            check(
                db.update(
                        "update sd_month set closed_by=?,closed_at=?,net=?,fee=? where ym=? and closed_at is null",
                        u.login,
                        now(),
                        totals.get("net"),
                        totals.get("fee"),
                        m)
                    == 1,
                "已锁账");
            audit(u, "结算锁账", m, "净业绩 " + totals.get("net") + " · 提成 " + totals.get("fee"));
          }
          default -> throw new ResponseStatusException(BAD_REQUEST, "未知操作");
        }
      }
    }
    db.update("update sd_store set revision=revision+1 where id=1");
    return Map.of("ok", true);
  }

  Map<String, Object> entry(User u, String code) {
    var list =
        db.queryForList(
            "select e.*,a.team from sd_entry e join sd_account a on e.login=a.login where e.code=?",
            code);
    allow(!list.isEmpty());
    var r = list.getFirst();
    allow(u.sees((String) r.get("login"), (String) r.get("team")));
    return r;
  }
}
