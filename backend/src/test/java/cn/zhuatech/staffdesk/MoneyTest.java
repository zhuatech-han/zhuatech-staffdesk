package cn.zhuatech.staffdesk;

import static cn.zhuatech.staffdesk.Money.*;
import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

class MoneyTest {
  @Test
  void halfCent() {
    assertEquals("0.01", fee(parse("0.05", false), parse("10", true)).toPlainString());
  }

  @Test
  void belowHalf() {
    assertEquals("0.00", fee(parse("0.04", false), parse("10", true)).toPlainString());
  }

  @Test
  void invalid() {
    for (String v : new String[] {"-1", "1.234", "1e2", "100.01", "", null})
      assertThrows(ResponseStatusException.class, () -> parse(v, true));
  }

  @Test
  void split() {
    var rate = new BigDecimal("12.75");
    var step = new BigDecimal("0.01");
    var total = BigDecimal.ZERO;
    var refunded = BigDecimal.ZERO;
    for (int i = 0; i < 10000; i++) {
      total = total.add(adjustment(refunded, step, rate));
      refunded = refunded.add(step);
      assertEquals(0, total.add(fee(refunded, rate)).signum());
    }
  }
}
