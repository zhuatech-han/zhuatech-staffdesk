// 知华科技 · https://www.zhuatech.cn/ · 微信 zhuatech / zhuatech2
package cn.zhuatech.staffdesk;

import static cn.zhuatech.staffdesk.Ledger.*;

import jakarta.servlet.http.*;
import java.math.*;
import java.util.*;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.transaction.annotation.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class Reports {
  final Ledger ledger;
  final NamedParameterJdbcTemplate db;

  Reports(Ledger ledger, org.springframework.jdbc.core.JdbcTemplate jdbc) {
    this.ledger = ledger;
    db = new NamedParameterJdbcTemplate(jdbc);
  }

  static final String BOARD =
      """
 select p.login,a.title,a.team,p.target,p.rate,
 coalesce(sum(case when e.state in ('已通过','已冲销') then e.amount end),0) net,
 coalesce(sum(case when e.state in ('已通过','已冲销') then e.fee end),0) fee,
 count(case when e.state='待复核' then 1 end) pending
 from sd_plan p join sd_account a on a.login=p.login
 left join sd_entry e on e.login=p.login and e.ym=p.ym
 where p.ym=:ym and %s group by p.login,a.title,a.team,p.target,p.rate
 """;
  static final String ENTRIES =
      """
 select e.*,a.title,a.team,
 if(e.state='已通过',e.amount+coalesce((select sum(z.amount) from sd_entry z where z.origin=e.code),0),null) remaining
 from sd_entry e join sd_account a on a.login=e.login where e.ym=:ym and %s
 """;

  static void format(Map<String, Object> row) {
    row.replaceAll((k, v) -> v instanceof BigDecimal n ? n.toPlainString() : v);
  }

  @GetMapping("/page")
  @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  public Object page(
      @RequestParam String kind,
      @RequestParam(defaultValue = "") String month,
      @RequestParam(defaultValue = "") String keyword,
      @RequestParam(defaultValue = "") String state,
      @RequestParam(defaultValue = "1") int page,
      HttpServletRequest req) {
    User u = ledger.current(req);
    require(keyword.length() <= 100 && page >= 1 && state.length() <= 12, "查询参数无效");
    var out = new LinkedHashMap<String, Object>();
    var months =
        db.getJdbcTemplate().queryForList("select ym from sd_month order by ym desc", String.class);
    String m = month.isEmpty() ? (months.isEmpty() ? "" : months.getFirst()) : ym(month);
    require(m.isEmpty() || months.contains(m), "月份不存在");
    out.put("months", months);
    out.put("month", m);
    out.put("active", ledger.active());
    out.put("account", u.login());
    out.put("today", now().toLocalDate());
    if (u.admin()) out.put("revision", ledger.revision());
    var args = new HashMap<String, Object>();
    args.put("ym", m);
    args.put("team", u.team());
    args.put("self", u.login());
    args.put("keyword", keyword.strip());
    args.put("state", state);
    String scope = u.admin() ? "1=1" : u.staff() ? "a.login=:self" : "binary a.team=binary :team";
    String source, fields, order;
    switch (kind) {
      case "accounts" -> {
        allow(u.admin());
        source =
            "select login,title,team,role_code,version,if(enabled,'启用','停用') state from sd_account";
        fields = "login,title,team,role_code";
        order = "login";
      }
      case "audit" -> {
        allow(u.admin());
        source = "select id,actor,event_name,subject,detail,happened from sd_audit";
        fields = "actor,event_name,subject,detail";
        order = "id desc";
      }
      case "months" -> {
        allow(u.admin());
        source = "select *,if(closed_at is null,'进行中','已锁账') state from sd_month";
        fields = "ym,closed_by";
        order = "ym desc";
      }
      case "entries", "board" -> {
        var board = BOARD.formatted(scope);
        var metrics =
            db.queryForMap(
                "select coalesce(sum(net),0) net,coalesce(sum(target),0) target,coalesce(sum(fee),0) fee,coalesce(sum(pending),0) pending from ("
                    + board
                    + ") b",
                args);
        format(metrics);
        out.put("metrics", metrics);
        if (kind.equals("entries")) {
          source = ENTRIES.formatted(scope);
          fields = "code,title,team,login,origin,memo";
          order = "created desc,code desc";
          out.put(
              "people",
              db.queryForList(
                  "select a.login,a.title,a.team from sd_account a where role_code='staff' and enabled=1 and "
                      + scope
                      + " order by a.login",
                  args));
        } else {
          source = "select b.*,round(100*net/nullif(target,0),2) progress from (" + board + ") b";
          fields = "login,title,team";
          order = "net desc,login";
        }
      }
      default ->
          throw new org.springframework.web.server.ResponseStatusException(
              org.springframework.http.HttpStatus.BAD_REQUEST, "未知列表");
    }
    String from =
        " from (" + source + ") r where locate(:keyword,concat_ws(' ', " + fields + "))>0";
    if (!state.isEmpty() && Set.of("accounts", "entries", "months").contains(kind))
      from += " and state=:state";
    int total = db.queryForObject("select count(*)" + from, args, Integer.class);
    int actual = Math.min(page, Math.max(1, (total + 9) / 10));
    args.put("skip", (actual - 1) * 10);
    var rows =
        db.queryForList("select *" + from + " order by " + order + " limit 10 offset :skip", args);
    rows.forEach(Reports::format);
    out.put("rows", rows);
    out.put("total", total);
    out.put("page", actual);
    return out;
  }
}
